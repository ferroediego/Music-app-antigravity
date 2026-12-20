package com.personal.musicapp.ui.stats

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.musicapp.data.model.StatsAggregator
import com.personal.musicapp.data.model.StatsSnapshot
import com.personal.musicapp.ui.components.ArtworkImage
import kotlinx.coroutines.launch

@Composable
fun StatsCardGeneratorDialog(
    snapshot: StatsSnapshot,
    dynamicAccent: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palettes = remember(dynamicAccent) { StatsCardPalettes.buildPalettes(dynamicAccent) }
    val topOptions = remember { listOf(5, 10, 15, 20) }

    var topOptionIdx by remember { mutableIntStateOf(1) } // Default: Top 10
    var paletteIdx by remember { mutableIntStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }

    val topCount = topOptions[topOptionIdx]
    val palette = palettes[paletteIdx % palettes.size]
    val styles = remember { StatsCardStyle.entries }
    val pagerState = rememberPagerState(pageCount = { styles.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF07080B),
            contentColor = Color.White,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top 3 circular controls: Close (X), Top N selector (5/10/15/20), Palette cycle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 36.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.background,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar",
                                tint = palette.onBackground
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.background,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = { topOptionIdx = (topOptionIdx + 1) % topOptions.size }) {
                            Text(
                                text = "$topCount",
                                color = palette.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.background,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = { paletteIdx = (paletteIdx + 1) % palettes.size }) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Trocar paleta",
                                tint = palette.onBackground
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "${styles[pagerState.currentPage].label} · ${palette.name} · Top $topCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )

                Spacer(Modifier.height(10.dp))

                // HorizontalPager with 2 lightweight preview styles
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        StatsShareableCardPreview(
                            snapshot = snapshot,
                            topCount = topCount,
                            palette = palette,
                            style = styles[page]
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Page dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(styles.size) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 20.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) palette.background else Color.White.copy(alpha = 0.35f)
                                )
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Bottom Action Buttons: SALVAR & COMPARTILHAR (strictly single-line, zero wrapping)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            scope.launch {
                                isExporting = true
                                val res = StatsCardRenderer.saveCardToGallery(
                                    context = context,
                                    snapshot = snapshot,
                                    topCount = topCount,
                                    palette = palette,
                                    style = styles[pagerState.currentPage]
                                )
                                isExporting = false
                                val msg = if (res.isSuccess) {
                                    "Card salvo em Pictures/PulseMusic!"
                                } else {
                                    "Erro ao salvar: ${res.exceptionOrNull()?.localizedMessage ?: "tente novamente"}"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isExporting,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.background,
                            contentColor = palette.onBackground
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.onBackground
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SALVAR",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            scope.launch {
                                isExporting = true
                                val res = StatsCardRenderer.buildShareIntent(
                                    context = context,
                                    snapshot = snapshot,
                                    topCount = topCount,
                                    palette = palette,
                                    style = styles[pagerState.currentPage]
                                )
                                isExporting = false
                                res.onSuccess { intent ->
                                    context.startActivity(intent)
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        "Erro ao compartilhar: ${err.localizedMessage ?: "tente novamente"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        enabled = !isExporting,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.background,
                            contentColor = palette.onBackground
                        ),
                        modifier = Modifier.weight(1.35f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "COMPARTILHAR",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsShareableCardPreview(
    snapshot: StatsSnapshot,
    topCount: Int,
    palette: StatsCardPalette,
    style: StatsCardStyle
) {
    val topTracks = remember(snapshot.rankedTracks, topCount) {
        snapshot.rankedTracks.take(topCount)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.background,
        contentColor = palette.onBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Card Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = palette.badgeFg,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Pulse Music",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground
                    )
                    Text(
                        text = "Mais tocadas • ${snapshot.range.cardTitleLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onBackground.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Summary Pills: listening time + up to 3 top artists with %
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardPill(
                    text = "⏱ ${StatsAggregator.formatCardDurationPill(snapshot.totalListenedMs)}",
                    palette = palette
                )
                snapshot.rankedArtists.take(3).forEach { artist ->
                    CardPill(
                        text = "${artist.percentage}% ${artist.artistName}",
                        palette = palette
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Detailed Hero #1
            if (style == StatsCardStyle.DETALHADO && topTracks.isNotEmpty()) {
                val hero = topTracks.first()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.badgeBg.copy(alpha = 0.16f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkImage(
                        uri = hero.albumArtUri,
                        trackUri = hero.trackUri,
                        contentDescription = hero.title,
                        cornerRadius = 10.dp,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#1 MAIS TOCADA · ${hero.playCount}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onBackground.copy(alpha = 0.8f)
                        )
                        Text(
                            text = hero.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hero.artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onBackground.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Numbered List 1..N
            if (topTracks.isEmpty()) {
                Text(
                    text = "Nenhuma reprodução válida neste período ainda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onBackground.copy(alpha = 0.8f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topTracks.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onBackground.copy(alpha = 0.78f),
                                modifier = Modifier.width(22.dp)
                            )
                            ArtworkImage(
                                uri = item.albumArtUri,
                                trackUri = item.trackUri,
                                contentDescription = item.title,
                                cornerRadius = 6.dp,
                                iconSize = 14.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${item.title} • ${item.artist}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.badgeBg)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${item.playCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.badgeFg
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Clean Footer (no third-party badges)
            Text(
                text = "Pulse Music",
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackground.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun CardPill(
    text: String,
    palette: StatsCardPalette
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, palette.chipBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = palette.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
