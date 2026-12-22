package com.focusguard.app.feature.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.ConfirmDialog
import com.focusguard.app.core.ui.components.FgCard
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.ScreenHeader
import com.focusguard.app.core.ui.components.SecondaryButton
import com.focusguard.app.core.ui.theme.FgColors
import com.focusguard.app.guard.GuardStatus
import com.focusguard.app.guard.SettingsIntents

@Composable
fun SetupScreen(viewModel: SetupViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDisclosure by remember { mutableStateOf(false) }

    // Re-check permissions whenever we return from Android settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.refresh()
        if (!granted) SettingsIntents.openNotifications(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.setup_title), onBack = onBack)
        MutedText(stringResource(R.string.setup_intro))

        GuardStatusCard(
            status = state.status,
            warning = state.missingPermissionsWarning,
            onEnable = {
                if (state.disclosureAccepted) viewModel.enable() else showDisclosure = true
            },
            onDisable = viewModel::disable,
        )

        PermissionCard(
            title = stringResource(R.string.perm_usage_title),
            description = stringResource(R.string.perm_usage_desc),
            granted = state.permissions.usageAccess,
            required = true,
            actionLabel = stringResource(R.string.perm_open_settings),
            onAction = { SettingsIntents.openUsageAccess(context) },
        )
        PermissionCard(
            title = stringResource(R.string.perm_overlay_title),
            description = stringResource(R.string.perm_overlay_desc),
            granted = state.permissions.overlay,
            required = true,
            actionLabel = stringResource(R.string.perm_open_settings),
            onAction = { SettingsIntents.openOverlay(context) },
        )
        PermissionCard(
            title = stringResource(R.string.perm_notif_title),
            description = stringResource(R.string.perm_notif_desc),
            granted = state.permissions.notifications,
            required = false,
            actionLabel = stringResource(R.string.perm_request),
            onAction = {
                if (Build.VERSION.SDK_INT >= 33) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    SettingsIntents.openNotifications(context)
                }
            },
        )
        PermissionCard(
            title = stringResource(R.string.perm_battery_title),
            description = stringResource(R.string.perm_battery_desc),
            granted = state.permissions.batteryUnrestricted,
            required = false,
            actionLabel = stringResource(R.string.perm_open_settings),
            onAction = { SettingsIntents.openBatteryOptimization(context) },
        )

        FgCard(title = stringResource(R.string.diag_title)) {
            val latency = state.latency
            if (latency == null) {
                MutedText(stringResource(R.string.diag_none))
            } else {
                Text(
                    text = stringResource(R.string.diag_values, latency.count, latency.lastMs, latency.avgMs, latency.maxMs),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            MutedText(stringResource(R.string.diag_note))
        }

        FgCard(title = stringResource(R.string.setup_oem_title)) {
            MutedText(stringResource(oemGuideRes(Build.MANUFACTURER)))
        }
    }

    if (showDisclosure) {
        ConfirmDialog(
            title = stringResource(R.string.setup_disclosure_title),
            body = stringResource(R.string.setup_disclosure_body),
            confirmText = stringResource(R.string.setup_disclosure_confirm),
            onConfirm = {
                showDisclosure = false
                viewModel.acceptDisclosure()
                viewModel.enable()
            },
            onDismiss = { showDisclosure = false },
        )
    }
}

private fun oemGuideRes(manufacturer: String): Int = when (manufacturer.lowercase()) {
    "xiaomi", "redmi", "poco" -> R.string.guide_xiaomi
    "samsung" -> R.string.guide_samsung
    "huawei", "honor" -> R.string.guide_huawei
    "oppo", "realme", "oneplus", "vivo" -> R.string.guide_oppo
    else -> R.string.guide_generic
}

@Composable
private fun GuardStatusCard(status: GuardStatus, warning: Boolean, onEnable: () -> Unit, onDisable: () -> Unit) {
    FgCard(title = stringResource(R.string.setup_guard_title)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(statusTextRes(status)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (status == GuardStatus.ACTIVE) FgColors.Success else MaterialTheme.colorScheme.error,
            )
        }
        if (warning || status == GuardStatus.PERMISSION_MISSING) {
            Text(
                text = stringResource(R.string.setup_need_permissions),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (status == GuardStatus.ACTIVE) {
            SecondaryButton(
                text = stringResource(R.string.setup_guard_disable),
                onClick = onDisable,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            PrimaryButton(
                text = stringResource(R.string.setup_guard_enable),
                onClick = onEnable,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

fun statusTextRes(status: GuardStatus): Int = when (status) {
    GuardStatus.ACTIVE -> R.string.status_active
    GuardStatus.DISABLED -> R.string.status_disabled
    GuardStatus.SERVICE_STOPPED -> R.string.status_stopped
    GuardStatus.PERMISSION_MISSING -> R.string.status_permission
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    required: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    FgCard(title = title) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(if (granted) R.string.perm_granted else R.string.perm_missing),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (granted) FgColors.Success else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(if (required) R.string.perm_required else R.string.perm_recommended),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MutedText(description)
        if (!granted) {
            SecondaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}
