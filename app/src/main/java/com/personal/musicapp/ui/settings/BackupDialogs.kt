package com.personal.musicapp.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.backup.BackupPreviewSummary
import com.personal.musicapp.data.backup.RestoreMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupRestoreConfirmDialog(
    summary: BackupPreviewSummary,
    isRestoring: Boolean,
    onConfirm: (RestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(RestoreMode.MERGE) }
    val dateText = remember(summary.exportedAt) {
        if (summary.exportedAt <= 0L) {
            "Data desconhecida"
        } else {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(summary.exportedAt))
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isRestoring) onDismiss() },
        title = {
            Text(
                text = "Restaurar Backup",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Backup v${summary.appVersion} (esquema ${summary.schemaVersion}) · $dateText",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SummaryLine("Playlists manuais", summary.playlistCount)
                        SummaryLine("Playlists inteligentes", summary.smartPlaylistCount)
                        SummaryLine("Favoritas", summary.favoriteCount)
                        SummaryLine("Histórico de reproduções", summary.playHistoryCount)
                        SummaryLine("Etiquetas de humor", summary.moodTagCount)
                        SummaryLine("Check-ins diários", summary.checkInCount)
                        SummaryLine("Presets DSP manuais", summary.customPresetCount)
                        SummaryLine("Tags editadas localmente", summary.overrideCount)
                        SummaryLine("Timelines de velocidade", summary.speedAutomationCount)
                        SummaryLine("Recordes de jogos", summary.gameScoreCount)
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Modo de restauração",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedMode == RestoreMode.MERGE,
                        onClick = { selectedMode = RestoreMode.MERGE },
                        enabled = !isRestoring,
                        label = { Text("Mesclar (Seguro)") }
                    )
                    FilterChip(
                        selected = selectedMode == RestoreMode.REPLACE,
                        onClick = { selectedMode = RestoreMode.REPLACE },
                        enabled = !isRestoring,
                        label = { Text("Substituir dados") }
                    )
                }

                Text(
                    text = if (selectedMode == RestoreMode.MERGE) {
                        "Preserva tudo o que já existe no aparelho e adiciona apenas itens novos, religando músicas por ID, nome do arquivo e duração."
                    } else {
                        "Atenção: apaga playlists, favoritos, histórico, humores, presets e preferências atuais antes de restaurar o arquivo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selectedMode == RestoreMode.REPLACE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isRestoring) {
                Text("Cancelar")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                enabled = !isRestoring,
                colors = if (selectedMode == RestoreMode.REPLACE) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(if (isRestoring) "Restaurando..." else "Restaurar")
            }
        }
    )
}

@Composable
private fun SummaryLine(label: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
