package com.personal.musicapp.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.musicapp.data.prefs.TrackTitleDisplayMode

/**
 * Reusable song title label supporting Compact (ellipsis), Marquee (scrolling),
 * and Expanded (full multi-line wrapping) modes across Library and Stats.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackTitleText(
    text: String,
    mode: TrackTitleDisplayMode,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    fontWeight: FontWeight? = null,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    when (mode) {
        TrackTitleDisplayMode.COMPACT -> Text(
            text = text,
            style = style,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )

        TrackTitleDisplayMode.MARQUEE -> Text(
            text = text,
            style = style,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                velocity = 36.dp
            )
        )

        TrackTitleDisplayMode.EXPANDED -> Text(
            text = text,
            style = style,
            fontWeight = fontWeight,
            color = color,
            maxLines = Int.MAX_VALUE,
            softWrap = true,
            modifier = modifier
        )
    }
}
