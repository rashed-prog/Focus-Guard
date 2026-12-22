package com.focusguard.app.guard

import android.content.Context
import android.graphics.PixelFormat
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.focusguard.app.core.ui.theme.FocusGuardTheme
import com.focusguard.app.domain.model.AccessPurpose
import com.focusguard.app.feature.guard.GuardFlowState
import com.focusguard.app.feature.guard.GuardScreen

interface GuardOverlayActions {
    fun onGoHome(packageName: String)
    fun onGrant(packageName: String, purpose: AccessPurpose, goal: String, minutes: Int)
}

/**
 * Full-screen, touch-blocking overlay (TYPE_APPLICATION_OVERLAY) hosting [GuardScreen].
 * It is focusable so it receives the Back key and the keyboard; touches never reach the app below.
 * Must be created and used on the main thread.
 */
class GuardOverlay(private val context: Context) {

    private val windowManager: WindowManager = context.getSystemService(WindowManager::class.java)
    private var root: OverlayRoot? = null
    private var owner: OverlayOwner? = null

    val isShowing: Boolean get() = root != null

    /** Replaces any overlay that is already visible. Throws if the overlay permission is missing. */
    fun show(content: GuardContent, actions: GuardOverlayActions) {
        check(Looper.myLooper() == Looper.getMainLooper()) { "overlay must be used on the main thread" }
        hide() // never two overlays at once
        val newOwner = OverlayOwner().also { it.create() }
        val flow = GuardFlowState()

        val composeView = ComposeView(context).apply {
            setContent {
                FocusGuardTheme {
                    GuardScreen(
                        content = content,
                        flow = flow,
                        onGoHome = { actions.onGoHome(content.packageName) },
                        onGrant = { purpose, goal, minutes ->
                            actions.onGrant(content.packageName, purpose, goal, minutes)
                        },
                    )
                }
            }
        }
        val newRoot = OverlayRoot(context) {
            // Back: step back inside the conditional flow, otherwise behave like "back to important work".
            if (!flow.back()) actions.onGoHome(content.packageName)
        }
        newRoot.addView(composeView)
        newRoot.setViewTreeLifecycleOwner(newOwner)
        newRoot.setViewTreeViewModelStoreOwner(newOwner)
        newRoot.setViewTreeSavedStateRegistryOwner(newOwner)

        try {
            windowManager.addView(newRoot, layoutParams())
        } catch (e: Exception) {
            newOwner.destroy()
            throw e // the caller fails closed (sends the user home)
        }
        root = newRoot
        owner = newOwner
        newOwner.resume()
    }

    fun hide() {
        val current = root ?: return
        root = null
        runCatching { windowManager.removeView(current) }
        owner?.destroy()
        owner = null
    }

    private fun layoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    }
}

private class OverlayRoot(context: Context, private val onBack: () -> Unit) : FrameLayout(context) {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) onBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

/** Minimal Lifecycle/SavedState/ViewModelStore owner so Compose can run inside a plain WindowManager view. */
private class OverlayOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    fun create() {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun resume() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
