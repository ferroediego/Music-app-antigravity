package com.personal.musicapp.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.model.MoodCategory
import com.personal.musicapp.data.model.SmartPlaylistDefinition
import com.personal.musicapp.data.model.SmartPlaylistRule
import com.personal.musicapp.data.model.SmartPlaylistSortOrder
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistEditorDialog(
    initial: SmartPlaylistDefinition?,
    onSave: (SmartPlaylistDefinition) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var favoritesOnly by remember(initial) { mutableStateOf(initial?.rule?.favoritesOnly ?: false) }
    var onlyCurrentMonth by remember(initial) { mutableStateOf(initial?.rule?.onlyPlayedInCurrentMonth ?: false) }
    var matchCurrentMood by remember(initial) { mutableStateOf(initial?.rule?.matchCurrentMood ?: false) }
    var selectedMoodKey by remember(initial) { mutableStateOf(initial?.rule?.moodKey) }
    var addedWithinDays by remember(initial) { mutableStateOf(initial?.rule?.addedWithinDays) }
    var minDurationMs by remember(initial) { mutableStateOf(initial?.rule?.minDurationMs) }
    var maxDurationMs by remember(initial) { mutableStateOf(initial?.rule?.maxDurationMs) }
    var minPlays by remember(initial) { mutableStateOf(initial?.rule?.minPlays) }
    var maxPlays by remember(initial) { mutableStateOf(initial?.rule?.maxPlays) }
    var sortBy by remember(initial) { mutableStateOf(initial?.rule?.sortBy ?: SmartPlaylistSortOrder.MOST_PLAYED) }
    var limit by remember(initial) { mutableStateOf(initial?.rule?.limit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Nova Playlist Inteligente" else "Editar Playlist Inteligente",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome da playlist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Apenas favoritas", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = favoritesOnly, onCheckedChange = { favoritesOnly = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Contar reproduções só do mês atual", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = onlyCurrentMonth, onCheckedChange = { onlyCurrentMonth = it })
                }

                Text("Humor", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = !matchCurrentMood && selectedMoodKey == null,
                        onClick = {
                            matchCurrentMood = false
                            selectedMoodKey = null
                        },
                        label = { Text("Qualquer") }
                    )
                    FilterChip(
                        selected = matchCurrentMood,
                        onClick = {
                            matchCurrentMood = true
                            selectedMoodKey = null
                        },
                        label = { Text("Humor atual") }
                    )
                    MoodCategory.entries.forEach { mood ->
                        FilterChip(
                            selected = !matchCurrentMood && selectedMoodKey == mood.key,
                            onClick = {
                                matchCurrentMood = false
                                selectedMoodKey = mood.key
                            },
                            label = { Text(mood.label) }
                        )
                    }
                }

                Text("Adicionadas nos últimos", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Qualquer", 7 to "7 dias", 30 to "30 dias", 90 to "90 dias").forEach { (days, label) ->
                        FilterChip(
                            selected = addedWithinDays == days,
                            onClick = { addedWithinDays = days },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Reproduções válidas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val options = listOf(
                        Triple(null, null, "Qualquer"),
                        Triple(null, 0, "0 (Nunca)"),
                        Triple(1, null, "≥ 1"),
                        Triple(3, null, "≥ 3"),
                        Triple(5, null, "≥ 5"),
                        Triple(10, null, "≥ 10")
                    )
                    options.forEach { (lo, hi, label) ->
                        FilterChip(
                            selected = minPlays == lo && maxPlays == hi,
                            onClick = {
                                minPlays = lo
                                maxPlays = hi
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Duração mínima", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Qualquer", 60_000L to "≥ 1m", 180_000L to "≥ 3m", 300_000L to "≥ 5m").forEach { (ms, label) ->
                        FilterChip(
                            selected = minDurationMs == ms,
                            onClick = { minDurationMs = ms },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Duração máxima", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Qualquer", 180_000L to "≤ 3m", 300_000L to "≤ 5m", 600_000L to "≤ 10m").forEach { (ms, label) ->
                        FilterChip(
                            selected = maxDurationMs == ms,
                            onClick = { maxDurationMs = ms },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Ordenação", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmartPlaylistSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = sortBy == order,
                            onClick = { sortBy = order },
                            label = { Text(order.label) }
                        )
                    }
                }

                Text("Limite de faixas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "Sem limite", 25 to "25", 50 to "50", 100 to "100").forEach { (cap, label) ->
                        FilterChip(
                            selected = limit == cap,
                            onClick = { limit = cap },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val accent: Long = selectedMoodKey
                        ?.let { MoodCategory.fromKey(it)?.color?.value?.shr(32)?.toLong() }
                        ?: initial?.accentArgb
                        ?: 0xFF7C5CFFL
                    val rule = SmartPlaylistRule(
                        moodKey = selectedMoodKey,
                        matchCurrentMood = matchCurrentMood,
                        favoritesOnly = favoritesOnly,
                        onlyPlayedInCurrentMonth = onlyCurrentMonth,
                        addedWithinDays = addedWithinDays,
                        minDurationMs = minDurationMs,
                        maxDurationMs = maxDurationMs,
                        minPlays = minPlays,
                        maxPlays = maxPlays,
                        sortBy = sortBy,
                        limit = limit
                    )
                    onSave(
                        SmartPlaylistDefinition(
                            id = initial?.id ?: "smart_custom_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            rule = rule,
                            isBuiltIn = initial?.isBuiltIn ?: false,
                            isHidden = false,
                            accentArgb = accent
                        )
                    )
                }
            ) {
                Text(if (initial == null) "Criar" else "Salvar")
            }
        }
    )
}
