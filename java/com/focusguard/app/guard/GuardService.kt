package com.focusguard.app.guard

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.MainActivity
import com.focusguard.app.R
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.domain.model.GuardEventType
import com.focusguard.app.domain.rules.AccessDecision
import com.focusguard.app.domain.rules.AccessRuleEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground service that watches which app is in front (only while the screen is on and unlocked)
 * and shows the stop overlay according to the user's rules.
 *
 * Threading: all state (rules, grants, state machine, overlay) is touched only on the main thread;
 * UsageStats and database work is moved to Dispatchers.IO.
 *
 * Robustness: the polling loop never exits on its own (every iteration is wrapped and backs off after an
 * error); losing a permission resets the state machine so enforcement resumes correctly when the
 * permission comes back; if the system kills the service it is restarted (START_STICKY) or restarted
 * when the app is next opened.
 */
class GuardService : Service() {

    // Last resort only: every coroutine below handles its own errors; this just prevents a crash.
    private val uncaught = CoroutineExceptionHandler { _, e -> Log.w(TAG, "uncaught: ${e.javaClass.simpleName}") }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + uncaught)
    private val machine = GuardStateMachine()
    private lateinit var overlay: GuardOverlay
    private lateinit var snapshot: GuardSnapshotHolder

    private var loopJob: Job? = null
    private var showJob: Job? = null
    private var permissionsOk = true
    private var grantInFlight = false

    private val debuggable: Boolean
        get() = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private val container get() = (application as FocusGuardApp).container

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        overlay = GuardOverlay(this)
        createChannel()
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(getString(R.string.guard_notif_active)),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
            )
        } catch (e: Exception) {
            // The system refused to start us as a foreground service (e.g. background-start restriction).
            Log.w(TAG, "startForeground refused: ${e.javaClass.simpleName}")
            stopSelf()
            return
        }
        GuardRuntime.setRunning(true)

        // Startup order (also after a reboot, which goes through BootReceiver -> this same onCreate):
        //  1. ONE collector follows the saved rules and grants live; it publishes a snapshot only once
        //     BOTH have been read from the database.
        //  2. the ONE detection loop starts only after that first snapshot exists, so the guard can
        //     never run with empty rules or with rules but without the user's active grants.
        snapshot = GuardSnapshotHolder(
            rules = container.appRules.observeRules(),
            grants = container.accessGrants.observeGrants(),
            onError = { logError("snapshot", it) },
        )
        scope.launch { snapshot.run() }
        scope.launch(Dispatchers.IO) {
            runCatching {
                // Entertainment grants from an older build are void; expired rows are just housekeeping.
                container.accessGrants.purgeLegacyEntertainment()
                container.accessGrants.purgeExpired(System.currentTimeMillis() - DAY_MS)
            }
        }
        loopJob = scope.launch {
            snapshot.awaitLoaded()
            runLoop()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        loopJob?.cancel()
        showJob?.cancel()
        if (::overlay.isInitialized) overlay.hide()
        scope.cancel()
        GuardRuntime.setRunning(false)
        super.onDestroy()
    }

    // ---- main loop -------------------------------------------------------------------------

    private suspend fun runLoop() {
        val detector = UsageStatsForegroundDetector(this)
        val power = getSystemService(PowerManager::class.java)
        val keyguard = getSystemService(KeyguardManager::class.java)
        var lastPermissionCheck = 0L

        while (true) {
            var pauseMs = IDLE_MS
            try {
                val now = System.currentTimeMillis()
                if (now - lastPermissionCheck >= PERMISSION_CHECK_MS) {
                    lastPermissionCheck = now
                    updatePermissionState(container.permissions.snapshot().coreGranted)
                }
                val active = permissionsOk && power.isInteractive && !keyguard.isKeyguardLocked
                if (active) {
                    tick(detector, now)
                    pauseMs = POLL_MS
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never let the loop die silently while the notification still says "active".
                logError("tick", e)
                pauseMs = ERROR_BACKOFF_MS
                runCatching { updatePermissionState(container.permissions.snapshot().coreGranted) }
            }
            delay(pauseMs)
        }
    }

    private suspend fun tick(detector: UsageStatsForegroundDetector, now: Long) {
        val foreground = withContext(Dispatchers.IO) { detector.poll(now) }
        val eventAtMs = detector.currentSinceMs
        val saved = snapshot.current ?: return // not loaded yet: never guard with empty data
        val decision = when {
            foreground == null || foreground == packageName -> AccessDecision.Allow
            else -> AccessRuleEngine.decide(foreground, saved.rules, saved.grants, now)
        }
        when (val action = machine.onForeground(foreground, decision, now)) {
            GuardAction.None -> Unit
            GuardAction.Hide -> {
                showJob?.cancel()
                overlay.hide()
            }
            is GuardAction.Show -> startShow(action, eventAtMs)
        }
    }

    private fun startShow(action: GuardAction.Show, eventAtMs: Long?) {
        showJob?.cancel()
        showJob = scope.launch {
            try {
                val content = withContext(Dispatchers.IO) { buildContentOrFallback(action) }
                val builtAt = System.currentTimeMillis()
                overlay.show(content, actions)
                val shownAt = System.currentTimeMillis()
                recordLatency(eventAtMs, builtAt, shownAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The overlay window could not be created (permission revoked mid-flight, window error).
                // Fail closed: never leave the user inside a guarded app without the stop screen.
                logError("overlay", e)
                overlay.hide()
                machine.onUserLeft(action.packageName, System.currentTimeMillis())
                goHome()
                return@launch
            }
            // Statistics are best-effort: a database error here must not close the overlay or affect enforcement.
            launch(Dispatchers.IO) {
                runCatching {
                    container.guardEvents.record(action.packageName, GuardEventType.SHOWN, System.currentTimeMillis())
                }
            }
        }
    }

    /** If the database is unreachable the stop screen must still appear, just without personal content. */
    private suspend fun buildContentOrFallback(action: GuardAction.Show): GuardContent = try {
        container.guardContentBuilder.build(action.packageName, action.blocking)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logError("content", e)
        GuardContent(
            packageName = action.packageName,
            appLabel = runCatching { container.installedApps.labelOf(action.packageName) }.getOrDefault(action.packageName),
            blocking = action.blocking,
            quote = null,
            longTermGoals = emptyList(),
            tasks = null,
            nowMillis = System.currentTimeMillis(),
        )
    }

    private fun recordLatency(eventAtMs: Long?, builtAt: Long, shownAt: Long) {
        if (eventAtMs == null) return
        val total = shownAt - eventAtMs
        // A very old event means the service started while the app was already open: not an "entry".
        if (total in 0..MAX_LATENCY_SAMPLE_MS) GuardRuntime.recordLatency(total)
        if (debuggable) {
            Log.i(TAG, "latency: event->overlay=${total}ms (event->contentReady=${builtAt - eventAtMs}ms, window=${shownAt - builtAt}ms)")
        }
    }

    private fun updatePermissionState(granted: Boolean) {
        if (granted == permissionsOk) return
        permissionsOk = granted
        if (!granted) {
            // Enforcement is impossible without the permissions; forget state so it restarts cleanly later.
            showJob?.cancel()
            overlay.hide()
            machine.reset()
        }
        val text = getString(if (granted) R.string.guard_notif_active else R.string.guard_notif_permission)
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    // ---- overlay callbacks -----------------------------------------------------------------

    private val actions = object : GuardOverlayActions {
        override fun onGoHome(packageName: String) {
            // Ignore taps from an overlay that is already gone and double taps.
            if (!overlay.isShowing) return
            val current = machine.state
            if (current is GuardStateMachine.State.Leaving && current.pkg == packageName) return
            val now = System.currentTimeMillis()
            machine.onUserLeft(packageName, now)
            goHome()
            scope.launch(Dispatchers.IO) {
                runCatching { container.guardEvents.record(packageName, GuardEventType.STOPPED, now) }
            }
        }

        override fun onGrant(packageName: String, purpose: AccessPurpose, goal: String, minutes: Int) {
            if (grantInFlight || !overlay.isShowing) return
            val saved = snapshot.current ?: return
            grantInFlight = true
            scope.launch {
                try {
                    val now = System.currentTimeMillis()
                    // Validates against the app's CURRENT rule (it may have changed while the overlay was
                    // open): entertainment, short goals, odd durations and non-conditional apps are refused.
                    val result = container.grantIssuer.issue(
                        packageName, purpose, goal, minutes, saved.rules[packageName], now,
                    )
                    if (result is GrantIssuer.Result.Granted) {
                        snapshot.addGrantLocally(result.grant)
                        machine.onGrantAccepted(packageName, now)
                        showJob?.cancel()
                        overlay.hide()
                    } else {
                        // Nothing was granted (refused or storage error): the stop screen stays.
                        Log.i(TAG, "grant not issued: ${result.javaClass.simpleName}")
                    }
                } finally {
                    grantInFlight = false
                }
            }
        }
    }

    private fun goHome() {
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            // If the system refuses, the state machine re-shows the overlay after the leave window.
            logError("goHome", e)
        }
    }

    private fun logError(where: String, e: Throwable) {
        Log.w(TAG, "$where failed: ${e.javaClass.simpleName}")
    }

    // ---- notification ----------------------------------------------------------------------

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.guard_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = getString(R.string.guard_channel_desc) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_guard)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(open)
            .build()
    }

    private companion object {
        const val TAG = "FocusGuard"
        const val CHANNEL_ID = "guard_status"
        const val NOTIFICATION_ID = 1001
        const val POLL_MS = 350L
        const val IDLE_MS = 2_000L
        const val ERROR_BACKOFF_MS = 2_000L
        const val PERMISSION_CHECK_MS = 3_000L
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val MAX_LATENCY_SAMPLE_MS = 15_000L
    }
}
