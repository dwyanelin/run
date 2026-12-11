package com.dwyanelin.run.updater

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.R
import com.dwyanelin.run.core.designsystem.theme.PureRunRunningAccent

private const val SHA256_PREVIEW_CHARS = 16

@Composable
internal fun UpdatePromptDialog(
    state: AppUpdateUiState,
    onOpenReleasePage: () -> Unit,
    onDismiss: () -> Unit
) {
    val updateInfo = state.availableUpdate ?: return
    val notes = updateInfo.releaseNotes.ifBlank {
        stringResource(R.string.update_dialog_default_notes)
    }
    val shortSha = updateInfo.expectedSha256.take(SHA256_PREVIEW_CHARS)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title, updateInfo.version.name),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.update_dialog_sha256_label, "$shortSha…"),
                    style = MaterialTheme.typography.labelMedium,
                    color = PureRunRunningAccent
                )
            }
        },
        confirmButton = {
            Button(onClick = onOpenReleasePage) {
                Text(text = stringResource(R.string.update_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.update_dialog_later))
            }
        }
    )
}
