package com.personal.musicapp.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object EmbeddedThumbnailCache {
    val cache = LruCache<String, Bitmap>(24)
}

@Composable
fun ArtworkImage(
    uri: Uri?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    trackUri: Uri? = null,
    thumbnailSizePx: Int = 256,
    cornerRadius: Dp = 10.dp,
    iconSize: Dp = 24.dp
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    var hasFailed by remember(uri, trackUri) { mutableStateOf(false) }
    var fallbackBitmap by remember(trackUri, thumbnailSizePx) {
        val key = trackUri?.let { "${it}_$thumbnailSizePx" }
        mutableStateOf(key?.let { EmbeddedThumbnailCache.cache.get(it) })
    }

    // Android 10+/14 embedded artwork fallback when MediaStore albumart URI fails
    LaunchedEffect(hasFailed, trackUri, thumbnailSizePx) {
        if (hasFailed && fallbackBitmap == null && trackUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val key = "${trackUri}_$thumbnailSizePx"
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.loadThumbnail(
                        trackUri,
                        Size(thumbnailSizePx, thumbnailSizePx),
                        null
                    )
                }.getOrNull()
            }
            if (loaded != null) {
                EmbeddedThumbnailCache.cache.put(key, loaded)
                fallbackBitmap = loaded
            }
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(iconSize)
        )

        val embedded = fallbackBitmap
        if (uri != null && !hasFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(uri)
                    .size(thumbnailSizePx)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { hasFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else if (embedded != null) {
            Image(
                bitmap = embedded.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1_000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
