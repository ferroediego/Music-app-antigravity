package com.personal.musicapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.musicapp.data.local.TrackMetaEntity
import com.personal.musicapp.data.local.TrackMetadataOverrideEntity
import com.personal.musicapp.data.model.Track
import com.personal.musicapp.data.scanner.TrackMetadataExtractor
import com.personal.musicapp.data.scanner.TrackTechnicalDetails
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FullTrackInfoDialog(
    track: Track,
    trackMeta: TrackMetaEntity?,
    overrideEntity: TrackMetadataOverrideEntity?,
    onSaveTagOverride: (TrackMetadataOverrideEntity) -> Unit,
    onClearTrackHistory: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var techDetails by remember(track.id) { mutableStateOf<TrackTechnicalDetails?>(null) }
    var showZoomedArt by remember { mutableStateOf(false) }
    var showEditTagsDialog by remember { mutableStateOf(false) }
    var showConfirmClearHistory by remember { mutableStateOf(false) }

    LaunchedEffect(track.id) {
        techDetails = TrackMetadataExtractor.extract(context, track)
    }

    val ptBr = remember { Locale("pt", "BR") }
    val dateTimeFormatter = remember(ptBr) {
        SimpleDateFormat("dd 'de' MMMM 'de' yyyy HH:mm", ptBr)
    }

    val formatEpochSec: (Long) -> String = { sec ->
        if (sec > 0L) dateTimeFormatter.format(Date(sec * 1_000L)) else "[desconhecido]"
    }
    val formatEpochMs: (Long?) -> String = { ms ->
        if (ms != null && ms > 0L) dateTimeFormatter.format(Date(ms)) else "Nunca reproduzida"
    }

    val sizeMbLabel = remember(track.sizeBytes, ptBr) {
        String.format(ptBr, "%.2f MB", track.sizeBytes / (1024f * 1024f))
    }

    val displayOrUnknown: (String?) -> String = { raw ->
        raw?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" } ?: "[desconhecido]"
    }

    val resolvedTitle = displayOrUnknown(overrideEntity?.title ?: track.title)
    val resolvedAlbum = displayOrUnknown(overrideEntity?.album ?: track.album)
    val resolvedArtist = displayOrUnknown(overrideEntity?.artist ?: track.artist)
    val resolvedAlbumArtist = displayOrUnknown(overrideEntity?.albumArtist ?: techDetails?.albumArtist)
    val resolvedComposer = displayOrUnknown(overrideEntity?.composer ?: techDetails?.composer)
    val resolvedGenre = displayOrUnknown(overrideEntity?.genre ?: techDetails?.genre)
    val resolvedLyricist = displayOrUnknown(overrideEntity?.lyricist ?: techDetails?.lyricist)
    val resolvedTrackNo = displayOrUnknown(overrideEntity?.trackNumber ?: techDetails?.trackNumber)
    val resolvedDiscNo = displayOrUnknown(overrideEntity?.discNumber ?: techDetails?.discNumber)
    val resolvedYear = displayOrUnknown(overrideEntity?.year ?: techDetails?.year)
    val resolvedComment = displayOrUnknown(overrideEntity?.comment ?: techDetails?.comment)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Informações da música",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: Cover + File Name + Breadcrumb Location
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clickable { showZoomedArt = true }
                        ) {
                            ArtworkImage(
                                uri = track.albumArtUri,
                                trackUri = track.uri,
                                contentDescription = track.album,
                                cornerRadius = 10.dp,
                                modifier = Modifier.size(68.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "Ampliar capa",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .size(14.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nome do arquivo",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = techDetails?.fileName ?: track.filePath.substringAfterLast('/'),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    InfoField(
                        label = "Localização",
                        value = techDetails?.locationBreadcrumb
                            ?: TrackMetadataExtractor.formatLocationBreadcrumb(track.filePath)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Section 2: Metadata / Tags
                    InfoField("Título", resolvedTitle)
                    InfoField("Álbum", resolvedAlbum)
                    InfoField("Artista", resolvedArtist)
                    InfoField("Artista do álbum", resolvedAlbumArtist)
                    InfoField("Compositores", resolvedComposer)
                    InfoField("Gênero", resolvedGenre)
                    InfoField("Letras por", resolvedLyricist)
                    InfoField("Número de faixa", resolvedTrackNo)
                    InfoField("Número do disco", resolvedDiscNo)
                    InfoField("Ano", resolvedYear)
                    InfoField("Comentário", resolvedComment)

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Section 3: Technical Audio Details
                    if (techDetails == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Lendo detalhes técnicos do áudio…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val tech = techDetails!!
                        InfoField("Duração", formatDuration(track.durationMs))
                        InfoField("Taxa de bits", tech.bitrateLabel)
                        InfoField("Frequência", tech.sampleRateLabel)
                        InfoField("Bits por amostra", tech.bitsPerSampleLabel)
                        InfoField("Formato", tech.formatName)
                        InfoField("Codificação", tech.codecName)
                        InfoField("Canais", tech.channelsLabel)
                        InfoField("Tamanho", sizeMbLabel)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Section 4: Library & Playback History (DATE_ADDED & DATE_MODIFIED converted sec -> ms!)
                    InfoField("Data em que entrou na biblioteca", formatEpochSec(track.dateAddedSec))
                    InfoField("Data de modificação", formatEpochSec(track.dateModifiedSec))
                    InfoField("Data da última reprodução", formatEpochMs(trackMeta?.lastPlayedAt))
                    val plays = trackMeta?.playCount ?: 0
                    InfoField(
                        "Reproduções válidas (regra dos 50%)",
                        if (plays == 1) "1 vez" else "$plays vezes"
                    )

                    if (plays > 0) {
                        TextButton(
                            onClick = { showConfirmClearHistory = true },
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "LIMPAR HISTÓRICO DE REPRODUÇÃO",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer: EDITAR TAGS | FEITO
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showEditTagsDialog = true }) {
                        Text(
                            text = "EDITAR TAGS",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "FEITO",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    // Zoomed artwork preview dialog
    if (showZoomedArt) {
        Dialog(onDismissRequest = { showZoomedArt = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                ArtworkImage(
                    uri = track.albumArtUri,
                    trackUri = track.uri,
                    thumbnailSizePx = 720,
                    contentDescription = track.album,
                    cornerRadius = 18.dp,
                    iconSize = 72.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clickable { showZoomedArt = false }
                )
            }
        }
    }

    // Confirm clear track history dialog
    if (showConfirmClearHistory) {
        AlertDialog(
            onDismissRequest = { showConfirmClearHistory = false },
            title = { Text("Limpar histórico desta música?") },
            text = {
                Text("Isso removerá apenas o histórico e a contagem de reproduções de \"${track.title}\". Seus favoritos, playlists e outras músicas permanecem intactos.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmClearHistory = false
                        onClearTrackHistory(track.id)
                    }
                ) {
                    Text("Limpar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearHistory = false }) { Text("Cancelar") }
            }
        )
    }

    // Local Room Tag Override Editor Dialog
    if (showEditTagsDialog) {
        EditTrackTagsDialog(
            track = track,
            existingOverride = overrideEntity,
            techDetails = techDetails,
            onDismiss = { showEditTagsDialog = false },
            onSave = { updated ->
                onSaveTagOverride(updated)
                showEditTagsDialog = false
            }
        )
    }
}

@Composable
private fun InfoField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditTrackTagsDialog(
    track: Track,
    existingOverride: TrackMetadataOverrideEntity?,
    techDetails: TrackTechnicalDetails?,
    onDismiss: () -> Unit,
    onSave: (TrackMetadataOverrideEntity) -> Unit
) {
    var title by remember { mutableStateOf(existingOverride?.title ?: track.title) }
    var artist by remember { mutableStateOf(existingOverride?.artist ?: track.artist) }
    var album by remember { mutableStateOf(existingOverride?.album ?: track.album) }
    var albumArtist by remember { mutableStateOf(existingOverride?.albumArtist ?: techDetails?.albumArtist.orEmpty()) }
    var composer by remember { mutableStateOf(existingOverride?.composer ?: techDetails?.composer.orEmpty()) }
    var genre by remember { mutableStateOf(existingOverride?.genre ?: techDetails?.genre.orEmpty()) }
    var lyricist by remember { mutableStateOf(existingOverride?.lyricist ?: techDetails?.lyricist.orEmpty()) }
    var trackNumber by remember { mutableStateOf(existingOverride?.trackNumber ?: techDetails?.trackNumber.orEmpty()) }
    var discNumber by remember { mutableStateOf(existingOverride?.discNumber ?: techDetails?.discNumber.orEmpty()) }
    var year by remember { mutableStateOf(existingOverride?.year ?: techDetails?.year.orEmpty()) }
    var comment by remember { mutableStateOf(existingOverride?.comment ?: techDetails?.comment.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar tags (local no app)") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Salvo com segurança no banco local Room (sem modificar ou corromper o arquivo original no Android 14).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TagInput("Título", title) { title = it }
                TagInput("Artista", artist) { artist = it }
                TagInput("Álbum", album) { album = it }
                TagInput("Artista do álbum", albumArtist) { albumArtist = it }
                TagInput("Compositores", composer) { composer = it }
                TagInput("Gênero", genre) { genre = it }
                TagInput("Letras por", lyricist) { lyricist = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = trackNumber,
                        onValueChange = { trackNumber = it },
                        label = { Text("Faixa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discNumber,
                        onValueChange = { discNumber = it },
                        label = { Text("Disco") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = year,
                        onValueChange = { year = it },
                        label = { Text("Ano") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TagInput("Comentário", comment) { comment = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean: (String) -> String? = { it.trim().ifBlank { null } }
                    onSave(
                        TrackMetadataOverrideEntity(
                            trackId = track.id,
                            title = clean(title),
                            artist = clean(artist),
                            album = clean(album),
                            albumArtist = clean(albumArtist),
                            composer = clean(composer),
                            genre = clean(genre),
                            lyricist = clean(lyricist),
                            trackNumber = clean(trackNumber),
                            discNumber = clean(discNumber),
                            year = clean(year),
                            comment = clean(comment),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            ) {
                Text("Salvar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun TagInput(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
