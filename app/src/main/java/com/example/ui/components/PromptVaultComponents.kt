package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.ui.layout.ContentScale
import coil.compose.SubcomposeAsyncImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PromptCategory
import com.example.ui.theme.CardHairline
import com.example.ui.theme.CatCodingBg
import com.example.ui.theme.CatCodingFg
import com.example.ui.theme.CatMarketingBg
import com.example.ui.theme.CatMarketingFg
import com.example.ui.theme.CatSystemBg
import com.example.ui.theme.CatSystemFg
import com.example.ui.theme.CatUncategorizedBg
import com.example.ui.theme.CatUncategorizedFg
import com.example.ui.theme.CloudSurface
import com.example.ui.theme.FrostedCardWhite
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LatencyFastBg
import com.example.ui.theme.LatencyFastDot
import com.example.ui.theme.LatencyFastFg
import com.example.ui.theme.LatencyMidBg
import com.example.ui.theme.LatencyMidDot
import com.example.ui.theme.LatencyMidFg
import com.example.ui.theme.LatencySlowBg
import com.example.ui.theme.LatencySlowDot
import com.example.ui.theme.LatencySlowFg
import com.example.ui.theme.LavenderHaze
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.RatingPillBg
import com.example.ui.theme.RatingPillFg
import com.example.ui.theme.RatingStarGold
import com.example.ui.theme.SkyMist
import com.example.ui.theme.SolidCardWhite
import com.example.ui.theme.SubtleSurfaceTint
import java.util.Locale

/**
 * Atmospheric soft editorial gradient fading from sky mist & lavender haze into clean cloud surface.
 */
@Composable
fun AtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CloudSurface)
            .drawWithCache {
                val verticalBrush = Brush.verticalGradient(
                    0.0f to SkyMist.copy(alpha = 0.72f),
                    0.28f to LavenderHaze.copy(alpha = 0.50f),
                    0.56f to CloudSurface,
                    1.0f to CloudSurface,
                )
                val topRightGlow = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = (size.width * 0.55f).coerceAtLeast(1f),
                )
                val leftGlow = Brush.radialGradient(
                    colors = listOf(LavenderHaze.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.18f),
                    radius = (size.width * 0.48f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(brush = verticalBrush)
                    drawCircle(brush = topRightGlow)
                    drawCircle(brush = leftGlow)
                }
            },
        content = content,
    )
}

@Composable
fun FrostedBentoCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    containerColor: Color = FrostedCardWhite,
    borderColor: Color = CardHairline,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun CategoryBadge(
    category: PromptCategory,
    modifier: Modifier = Modifier,
    isUncategorized: Boolean = false,
) {
    val (bg, fg, label) = if (isUncategorized) {
        Triple(CatUncategorizedBg, CatUncategorizedFg, "Uncategorized")
    } else {
        when (category) {
            PromptCategory.Coding -> Triple(CatCodingBg, CatCodingFg, category.label)
            PromptCategory.System -> Triple(CatSystemBg, CatSystemFg, category.label)
            PromptCategory.Marketing -> Triple(CatMarketingBg, CatMarketingFg, category.label)
        }
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * Persistent non-blocking top banner shown whenever connectivity is lost.
 * Automatically clears once [ConnectivityMonitor] reports connectivity restored.
 */
@Composable
fun OfflineStatusBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("offline_status_banner"),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFFFBEB),
        border = BorderStroke(1.dp, LatencyMidDot.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = LatencyMidFg,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "You're offline — changes sync when reconnected",
                style = MaterialTheme.typography.labelMedium,
                color = LatencyMidFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Circular Google profile avatar with styled initial fallback when photoUrl is null or fails.
 */
@Composable
fun UserAvatar(
    photoUrl: String?,
    displayName: String?,
    email: String?,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val initial = remember(displayName, email) {
        displayName?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
            ?: email?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
            ?: "U"
    }
    val contentDesc = remember(displayName, email) {
        val label = displayName?.takeIf { it.isNotBlank() }
            ?: email?.takeIf { it.isNotBlank() }
            ?: "Signed-in user"
        "Profile avatar for $label"
    }

    Surface(
        modifier = modifier.size(size).testTag("user_profile_avatar"),
        shape = CircleShape,
        color = Color(0xFFECEEFF),
        border = BorderStroke(1.dp, CardHairline),
    ) {
        if (!photoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = photoUrl,
                contentDescription = contentDesc,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                error = {
                    AvatarInitialFallback(initial = initial)
                },
                loading = {
                    AvatarInitialFallback(initial = initial)
                },
            )
        } else {
            AvatarInitialFallback(initial = initial)
        }
    }
}

@Composable
private fun AvatarInitialFallback(initial: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF2B278F),
            maxLines = 1,
        )
    }
}

@Composable
fun RatingBadge(
    rating: Double,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = RatingPillBg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = RatingStarGold,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = String.format(Locale.US, "%.1f", rating),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = RatingPillFg,
                maxLines = 1,
            )
        }
    }
}

/**
 * Semantic monospace latency badge:
 * < 1000ms = green, 1000..2500ms = amber, > 2500ms = red.
 */
@Composable
fun LatencyBadge(
    latencyMs: Int?,
    modifier: Modifier = Modifier,
    prefix: String? = null,
) {
    if (latencyMs == null) {
        Surface(
            modifier = modifier,
            shape = CircleShape,
            color = SubtleSurfaceTint,
        ) {
            Text(
                text = "Not tested",
                style = MonoBadgeStyle,
                color = InkSecondary,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
        return
    }

    val (bg, fg, dot) = when {
        latencyMs < 1000 -> Triple(LatencyFastBg, LatencyFastFg, LatencyFastDot)
        latencyMs <= 2500 -> Triple(LatencyMidBg, LatencyMidFg, LatencyMidDot)
        else -> Triple(LatencySlowBg, LatencySlowFg, LatencySlowDot)
    }
    val label = if (prefix != null) "$prefix $latencyMs ms" else "$latencyMs ms"

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, dot.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
            Text(
                text = label,
                style = MonoBadgeStyle,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun VersionTag(
    versionNotes: String,
    modifier: Modifier = Modifier,
) {
    if (versionNotes.isBlank()) return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = SubtleSurfaceTint,
    ) {
        Text(
            text = versionNotes,
            style = MonoBadgeStyle,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) IndigoPrimary else FrostedCardWhite,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else InkPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_fg",
    )
    val borderColor = if (selected) IndigoPrimary else CardHairline

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
    }
}

/**
 * Floating editorial bottom pill dock (`+ Create new`) inspired by the attached bento reference.
 */
@Composable
fun FloatingCreateDock(
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .testTag("create_prompt_fab")
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onCreateClick,
            ),
        shape = CircleShape,
        color = InkPrimary,
        shadowElevation = 6.dp,
        border = BorderStroke(1.5.dp, SolidCardWhite.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(SolidCardWhite.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.create_new),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTestTag: String = "dialog_confirm_button",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidCardWhite,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp).testTag("dialog_cancel_button"),
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                shape = CircleShape,
                modifier = Modifier.height(48.dp).testTag(confirmTestTag),
            ) {
                Text(confirmLabel)
            }
        },
    )
}
