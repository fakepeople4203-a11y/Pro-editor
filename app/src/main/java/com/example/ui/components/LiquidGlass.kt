package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalStudioPalette

/**
 * Checks Android accessibility reduced-motion setting safely (defaults to false in tests/fallback).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Cohesive Liquid Glass design tokens derived from the active [LocalStudioPalette].
 */
object LiquidGlassTokens {
    val SpecularWhiteTop = Color.White.copy(alpha = 0.22f)
    val SpecularWhiteMid = Color.White.copy(alpha = 0.06f)
    val SpecularWhiteSoft = Color.White.copy(alpha = 0.12f)
    val DeepGlassTint = Color(0xFF14102A)
    val HighlightCyan = Color(0xFF67DCEB)
    val HighlightSilver = Color(0xFFF1EEFF)
    val HairlineWidth: Dp = 0.9.dp
}

/**
 * Applies translucent frosted Liquid Glass background, diagonal specular sheen,
 * inner luminous rim highlight, and delicate violet-silver hairline border.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(18.dp),
    tintColor: Color = Color.Unspecified,
    borderTint: Color = Color.Unspecified,
    elevation: Dp = 4.dp,
    alphaOverride: Float? = null,
    highlightTopEdge: Boolean = true,
    cornerRadiusDp: Dp = 18.dp
): Modifier {
    val palette = LocalStudioPalette.current
    val baseSurface = if (tintColor == Color.Unspecified) palette.cardSurface else tintColor
    val effectiveAlpha = alphaOverride ?: baseSurface.alpha.coerceIn(0.46f, 0.90f)
    val topFill = baseSurface.copy(alpha = (effectiveAlpha * 0.98f).coerceIn(0.40f, 0.92f))
    val bottomFill = palette.secondaryBackground.copy(alpha = (effectiveAlpha * 0.88f).coerceIn(0.48f, 0.94f))
    val resolvedBorder = if (borderTint == Color.Unspecified) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                palette.primary.copy(alpha = 0.34f),
                palette.secondary.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                borderTint.copy(alpha = (borderTint.alpha * 1.1f).coerceAtMost(0.95f)),
                Color.White.copy(alpha = 0.14f),
                borderTint.copy(alpha = (borderTint.alpha * 0.55f).coerceAtLeast(0.18f))
            )
        )
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = palette.secondaryBackground.copy(alpha = 0.65f),
            spotColor = palette.primary.copy(alpha = 0.18f)
        )
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(topFill, bottomFill),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        )
        .drawWithContent {
            drawContent()
            if (highlightTopEdge && size.width > 12f && size.height > 12f) {
                val radiusPx = cornerRadiusDp.toPx().coerceAtMost(size.minDimension / 2f)
                // Soft top specular glass reflection band
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.11f),
                            Color.White.copy(alpha = 0.02f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = (size.height * 0.42f).coerceAtLeast(16f)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
                // Delicate inner top highlight line
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.10f),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                    cornerRadius = CornerRadius((radiusPx - 1.dp.toPx()).coerceAtLeast(0f)),
                    style = Stroke(width = 0.6.dp.toPx())
                )
            }
        }
        .border(width = LiquidGlassTokens.HairlineWidth, brush = resolvedBorder, shape = shape)
}

/**
 * Translucent Liquid Glass card container with optional press micro-scale feedback.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    tintColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    cornerRadius: Dp = 18.dp,
    elevation: Dp = 4.dp,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_card_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassSurface(
                shape = shape,
                tintColor = tintColor,
                borderTint = borderColor,
                elevation = elevation,
                cornerRadiusDp = cornerRadius
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(
                            color = LocalStudioPalette.current.primary.copy(alpha = 0.28f)
                        ),
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Translucent Liquid Glass button for dashboard, toolbar, settings & dialog actions.
 * Enforces >= 48.dp touch target height and subtle specular rim + pressed spring feedback.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = LocalStudioPalette.current.primary,
    enabled: Boolean = true,
    prominent: Boolean = false,
    testTag: String = "glass_button"
) {
    val palette = LocalStudioPalette.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glass_btn_scale"
    )
    val shape = RoundedCornerShape(14.dp)
    val fgColor = when {
        !enabled -> palette.textTertiary
        prominent -> palette.onPrimary
        else -> palette.textPrimary
    }
    val fillBrush = when {
        !enabled -> Brush.linearGradient(
            listOf(palette.cardHigh.copy(alpha = 0.38f), palette.secondaryBackground.copy(alpha = 0.45f))
        )
        prominent -> Brush.linearGradient(
            listOf(accent.copy(alpha = 0.92f), palette.secondary.copy(alpha = 0.88f))
        )
        else -> Brush.linearGradient(
            listOf(accent.copy(alpha = 0.24f), palette.cardSurfaceSolid.copy(alpha = 0.72f))
        )
    }
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (enabled) (if (prominent) 0.42f else 0.26f) else 0.08f),
            accent.copy(alpha = if (enabled) 0.48f else 0.14f),
            Color.White.copy(alpha = if (enabled) 0.10f else 0.04f)
        )
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(fillBrush)
            .drawWithContent {
                drawContent()
                if (enabled) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (prominent) 0.22f else 0.11f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.52f
                        ),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    )
                }
            }
            .border(0.95.dp, borderBrush, shape)
            .testTag(testTag)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.24f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Prominent hero Liquid Glass CTA (used for dashboard "New Video" primary action).
 */
@Composable
fun GlassHeroCta(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    testTag: String = "glass_hero_cta"
) {
    val palette = LocalStudioPalette.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.982f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_hero_scale"
    )
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = palette.primary.copy(alpha = 0.35f),
                spotColor = palette.secondary.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = 0.42f),
                        palette.cardSurfaceSolid.copy(alpha = 0.88f),
                        palette.secondary.copy(alpha = 0.22f)
                    )
                )
            )
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.7f, size.height * 0.65f)
                    ),
                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                )
            }
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.42f),
                        palette.primary.copy(alpha = 0.78f),
                        palette.secondary.copy(alpha = 0.55f)
                    )
                ),
                shape = shape
            )
            .testTag(testTag)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.25f)),
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(listOf(palette.primary, palette.secondary))
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = palette.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (!badgeText.isNullOrBlank()) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontSize = 10.sp),
                        color = palette.secondary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Translucent glass navigation bar / rail container surface with luminous edge hairline.
 */
@Composable
fun GlassNavigationSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(0.dp),
    content: @Composable () -> Unit
) {
    val palette = LocalStudioPalette.current
    Surface(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.cardSurfaceSolid.copy(alpha = 0.78f),
                        palette.secondaryBackground.copy(alpha = 0.90f)
                    )
                )
            ),
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(
            0.85.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.18f),
                    palette.primary.copy(alpha = 0.25f),
                    palette.secondary.copy(alpha = 0.14f)
                )
            )
        ),
        tonalElevation = 0.dp
    ) {
        content()
    }
}

/**
 * Translucent Liquid Glass OutlinedTextField colors preserving crisp English & Urdu readability.
 */
@Composable
fun glassTextFieldColors(): TextFieldColors {
    val palette = LocalStudioPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        disabledTextColor = palette.textTertiary,
        focusedContainerColor = palette.cardSurfaceSolid.copy(alpha = 0.62f),
        unfocusedContainerColor = palette.secondaryBackground.copy(alpha = 0.52f),
        disabledContainerColor = palette.secondaryBackground.copy(alpha = 0.30f),
        focusedBorderColor = palette.primary.copy(alpha = 0.85f),
        unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
        cursorColor = palette.secondary,
        focusedLabelColor = palette.primary,
        unfocusedLabelColor = palette.textSecondary,
        focusedPlaceholderColor = palette.textTertiary,
        unfocusedPlaceholderColor = palette.textTertiary
    )
}
