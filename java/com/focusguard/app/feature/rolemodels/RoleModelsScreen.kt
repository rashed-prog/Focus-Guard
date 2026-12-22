package com.focusguard.app.feature.rolemodels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.ui.components.MutedText
import com.focusguard.app.core.ui.components.PrimaryButton
import com.focusguard.app.core.ui.components.RoleModelAvatar
import com.focusguard.app.core.ui.components.ScreenHeader

@Composable
fun RoleModelsScreen(
    viewModel: RoleModelsViewModel,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val items by viewModel.items.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.rm_title), onBack = onBack)
        Spacer(Modifier.height(12.dp))

        val list = items
        when {
            list == null -> Unit
            list.isEmpty() -> MutedText(stringResource(R.string.rm_empty), Modifier.weight(1f))
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(list, key = { it.roleModel.id }) { rm ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(rm.roleModel.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoleModelAvatar(name = rm.roleModel.name, imagePath = rm.roleModel.imagePath)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rm.roleModel.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val subtitle = listOf(
                                    rm.roleModel.field,
                                    stringResource(R.string.rm_quotes_count, rm.quotes.size),
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                MutedText(subtitle)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = stringResource(R.string.rm_add),
            onClick = { onOpen(NEW_ROLE_MODEL_ID) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

const val NEW_ROLE_MODEL_ID = 0L
