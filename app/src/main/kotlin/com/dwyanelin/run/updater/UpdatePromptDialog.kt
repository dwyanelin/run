package com.dwyanelin.run.updater

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.R
import com.dwyanelin.run.core.designsystem.theme.PureRunDangerAccent
import com.dwyanelin.run.core.designsystem.theme.PureRunRunningAccent

@Composable
internal fun UpdatePromptDialog(
    state: AppUpdateUiState,
    onConfirmUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val updateInfo = state.availableUpdate ?: return
    val notes = updateInfo.releaseNotes.ifBlank {
        stringResource(R.string.update_dialog_default_notes)
    }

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
                if (state.isDownloading) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = PureRunRunningAccent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.update_dialog_downloading),
                        style = MaterialTheme.typography.labelMedium,
                        color = PureRunRunningAccent
                    )
                }
                val errorType = state.errorType
                if (errorType != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val errorRes = when (errorType) {
                        UpdateErrorType.CHECKSUM_MISMATCH -> R.string.update_error_checksum_mismatch
                        UpdateErrorType.DOWNLOAD_FAILED -> R.string.update_error_download_failed
                    }
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureRunDangerAccent
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmUpdate,
                enabled = !state.isDownloading
            ) {
                Text(text = stringResource(R.string.update_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isDownloading
            ) {
                Text(text = stringResource(R.string.update_dialog_later))
            }
        }
    )
}
