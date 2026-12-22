package com.focusguard.app.feature.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.ConfirmDialog
import com.focusguard.app.core.ui.components.FgCard
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.ScreenHeader
import com.focusguard.app.core.ui.components.SecondaryButton

@Composable
fun PrivacyScreen(viewModel: PrivacyViewModel, onBack: () -> Unit, onWiped: () -> Unit) {
    val wiped by viewModel.wiped.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(wiped) { if (wiped) onWiped() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.privacy_title), onBack = onBack)

        FgCard(title = stringResource(R.string.privacy_what_title)) {
            MutedText(stringResource(R.string.privacy_point_local))
            MutedText(stringResource(R.string.privacy_point_nonet))
            MutedText(stringResource(R.string.privacy_point_noads))
            MutedText(stringResource(R.string.privacy_point_usage))
        }

        FgCard(title = stringResource(R.string.privacy_delete)) {
            MutedText(stringResource(R.string.privacy_delete_confirm_body))
            SecondaryButton(
                text = stringResource(R.string.privacy_delete),
                onClick = { confirm = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.privacy_delete_confirm_title),
            body = stringResource(R.string.privacy_delete_confirm_body),
            confirmText = stringResource(R.string.privacy_delete_confirm),
            destructive = true,
            onConfirm = {
                confirm = false
                viewModel.deleteAll()
            },
            onDismiss = { confirm = false },
        )
    }
}
