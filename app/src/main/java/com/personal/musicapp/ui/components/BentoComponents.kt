package com.personal.musicapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.musicapp.ui.theme.iosPressScale

/**
 * Clean iOS Soft Bento container card with generous corners (24.dp), 1.dp hairline border,
 * and subtle elevation compatible with Light, Dark, and AMOLED themes (zero continuous blur).
 */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isLight) 0.72f else 0.55f)
        ),
        shadowElevation = if (isLight) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .iosPressScale(interactionSource)
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            )
    ) {
        Column(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/**
 * Pastel/Tinted Hero Bento Card inspired by the reference design:
 * soft pastel accent gradient in Light mode and refined dark translucent tint in Dark/AMOLED.
 */
@Composable
fun BentoHeroCard(
    badgeText: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val shape = RoundedCornerShape(26.dp)
    val startColor = if (isLight) {
        lerp(Color.White, accentColor, 0.22f)
    } else {
        lerp(MaterialTheme.colorScheme.surfaceContainerLow, accentColor, 0.24f)
    }
    val endColor = if (isLight) {
        lerp(Color.White, accentColor, 0.10f)
    } else {
        lerp(MaterialTheme.colorScheme.surfaceContainerLow, accentColor, 0.08f)
    }
    val badgeBg = if (isLight) Color.White.copy(alpha = 0.86f) else Color.White.copy(alpha = 0.10f)
    val titleColor = if (isLight) Color(0xFF10131C) else MaterialTheme.colorScheme.onSurface
    val subColor = if (isLight) Color(0xFF3E4659) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (isLight) accentColor.copy(alpha = 0.18f) else accentColor.copy(alpha = 0.28f)
        ),
        shadowElevation = if (isLight) 2.dp else 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (trailing != null) {
                    Spacer(Modifier.width(12.dp))
                    trailing()
                }
            }

            if (footer != null) {
                Spacer(Modifier.height(12.dp))
                footer()
            }
        }
    }
}

/**
 * High-contrast pill filter chip matching the iOS Soft Bento reference:
 * - Light mode selected: solid near-black (#14161F) with crisp white text.
 * - Dark/AMOLED mode selected: solid high-contrast light/primary pill with dark text.
 */
@Composable
fun BentoPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable RowScope.() -> Unit)? = null
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val interactionSource = remember { MutableInteractionSource() }

    val targetBg = when {
        selected && isLight -> Color(0xFF14161F)
        selected && !isLight -> MaterialTheme.colorScheme.primary
        !selected && isLight -> Color.White
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val targetFg = when {
        selected && isLight -> Color.White
        selected && !isLight -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val bg by animateColorAsState(targetValue = targetBg, animationSpec = tween(180), label = "pillBg")
    val fg by animateColorAsState(targetValue = targetFg, animationSpec = tween(180), label = "pillFg")

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = if (selected) null else BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isLight) 0.78f else 0.55f)
        ),
        modifier = modifier
            .iosPressScale(interactionSource, pressedScale = 0.95f)
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leading != null) {
                leading()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Circular soft top-bar action button matching the iOS Soft Bento reference.
 */
@Composable
fun BentoCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 40.dp
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = CircleShape,
        color = if (isLight) Color.White else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isLight) 0.8f else 0.55f)
        ),
        shadowElevation = if (isLight) 1.5.dp else 0.dp,
        modifier = modifier
            .size(size)
            .iosPressScale(interactionSource, pressedScale = 0.92f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
