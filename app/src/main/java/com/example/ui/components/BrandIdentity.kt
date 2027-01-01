package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalStudioPalette

const val APP_BRAND_NAME = "Pro Editor"
const val CREATOR_BRAND_NAME = "Yaseen EditX"

/**
 * Custom scalable geometric Pro Editor logo mark drawn natively with Compose Canvas
 * (sculpted glass prism play-blade + twin timeline blade ribbons + keyframe diamond).
 * Scales crisply from compact 20.dp navigation icons up to 140.dp splash & about marks.
 */
@Composable
fun ProEditorLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    showContainer: Boolean = true,
    contentDescription: String = "$APP_BRAND_NAME logo"
) {
    val palette = LocalStudioPalette.current
    val corner = size * 0.25f
    val shape = RoundedCornerShape(corner)
    val baseModifier = modifier
        .size(size)
        .testTag("pro_editor_logo_mark")
        .semantics { this.contentDescription = contentDescription }
        .then(
            if (showContainer) {
                Modifier
                    .shadow(
                        elevation = (size * 0.14f).coerceAtMost(12.dp),
                        shape = shape,
                        ambientColor = palette.primary.copy(alpha = 0.35f),
                        spotColor = palette.secondary.copy(alpha = 0.28f)
                    )
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1A1338), Color(0xFF0D0A1A), Color(0xFF0B132B))
                        )
                    )
                    .border(
                        width = (size * 0.025f).coerceIn(0.8.dp, 2.dp),
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.45f),
                                palette.primary.copy(alpha = 0.72f),
                                palette.secondary.copy(alpha = 0.45f)
                            )
                        ),
                        shape = shape
                    )
            } else {
                Modifier
            }
        )

    Box(modifier = baseModifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.12f)) {
            val w = this.size.width
            val h = this.size.height

            // Lower rear timeline ribbon (ice cyan -> indigo)
            val ribbonBottom = Path().apply {
                moveTo(w * 0.04f, h * 0.62f)
                lineTo(w * 0.34f, h * 0.44f)
                lineTo(w * 0.34f, h * 0.60f)
                lineTo(w * 0.04f, h * 0.78f)
                close()
            }
            drawPath(
                path = ribbonBottom,
                brush = Brush.linearGradient(
                    colors = listOf(palette.secondary, Color(0xFF6366F1)),
                    start = Offset(0f, h * 0.6f),
                    end = Offset(w * 0.36f, h * 0.6f)
                )
            )

            // Upper timeline ribbon (silver -> electric violet)
            val ribbonTop = Path().apply {
                moveTo(w * 0.04f, h * 0.32f)
                lineTo(w * 0.44f, h * 0.14f)
                lineTo(w * 0.44f, h * 0.30f)
                lineTo(w * 0.04f, h * 0.48f)
                close()
            }
            drawPath(
                path = ribbonTop,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF1EEFF), palette.primary),
                    start = Offset(0f, h * 0.15f),
                    end = Offset(w * 0.44f, h * 0.45f)
                )
            )

            // Main sculpted prism play-blade
            val playBlade = Path().apply {
                moveTo(w * 0.32f, h * 0.15f)
                cubicTo(w * 0.32f, h * 0.08f, w * 0.39f, h * 0.05f, w * 0.45f, h * 0.09f)
                lineTo(w * 0.90f, h * 0.39f)
                cubicTo(w * 0.96f, h * 0.43f, w * 0.96f, h * 0.51f, w * 0.90f, h * 0.55f)
                lineTo(w * 0.45f, h * 0.80f)
                cubicTo(w * 0.39f, h * 0.84f, w * 0.32f, h * 0.80f, w * 0.32f, h * 0.73f)
                close()
            }
            drawPath(
                path = playBlade,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFC4B5FD), palette.primary, Color(0xFF6366F1), palette.secondary),
                    start = Offset(w * 0.3f, h * 0.08f),
                    end = Offset(w * 0.95f, h * 0.78f)
                )
            )

            // Upper glass facet reflection on play-blade
            val facet = Path().apply {
                moveTo(w * 0.32f, h * 0.15f)
                cubicTo(w * 0.32f, h * 0.08f, w * 0.39f, h * 0.05f, w * 0.45f, h * 0.09f)
                lineTo(w * 0.90f, h * 0.39f)
                lineTo(w * 0.94f, h * 0.47f)
                lineTo(w * 0.32f, h * 0.48f)
                close()
            }
            drawPath(path = facet, color = Color.White.copy(alpha = 0.24f))

            // Fine prism rim edge
            drawPath(
                path = playBlade,
                color = Color.White.copy(alpha = 0.35f),
                style = Stroke(width = (w * 0.02f).coerceAtLeast(0.8f))
            )

            // Bottom timeline bar + keyframe diamond
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        palette.secondary.copy(alpha = 0.35f),
                        Color(0xFFE8EAF6).copy(alpha = 0.92f),
                        palette.secondary.copy(alpha = 0.35f)
                    )
                ),
                topLeft = Offset(w * 0.14f, h * 0.88f),
                size = Size(w * 0.72f, h * 0.07f),
                cornerRadius = CornerRadius(h * 0.04f, h * 0.04f)
            )
            val diamond = Path().apply {
                moveTo(w * 0.50f, h * 0.83f)
                lineTo(w * 0.57f, h * 0.915f)
                lineTo(w * 0.50f, h * 1.00f)
                lineTo(w * 0.43f, h * 0.915f)
                close()
            }
            drawPath(path = diamond, color = Color(0xFFF5F3FF))
        }
    }
}

/**
 * Circular / monogram creator mark representing Yaseen EditX for Profile, About & Settings branding.
 */
@Composable
fun YaseenEditXCreatorMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val palette = LocalStudioPalette.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1F1644), Color(0xFF0E0B1E), Color(0xFF132441))
                )
            )
            .border(
                width = (size * 0.03f).coerceIn(1.dp, 2.5.dp),
                brush = Brush.linearGradient(
                    listOf(palette.gold, palette.primary, palette.secondary)
                ),
                shape = CircleShape
            )
            .testTag("yaseen_editx_creator_mark"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "YX",
                color = Color(0xFFF5F3FF),
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.34f).sp,
                letterSpacing = 1.sp
            )
            Box(
                modifier = Modifier
                    .size(width = size * 0.36f, height = (size * 0.045f).coerceAtLeast(1.5.dp))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(palette.primary, palette.secondary)))
            )
        }
    }
}

/**
 * Glass pill badge carrying the official creator brand identity: YASEEN EDITX.
 */
@Composable
fun YaseenEditXCreatorBadge(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalStudioPalette.current
    val shape = RoundedCornerShape(50)
    Surface(
        modifier = modifier
            .clip(shape)
            .testTag("yaseen_editx_badge")
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = palette.primary.copy(alpha = 0.16f),
        border = BorderStroke(
            0.9.dp,
            Brush.linearGradient(
                listOf(palette.gold.copy(alpha = 0.65f), palette.primary.copy(alpha = 0.50f), palette.secondary.copy(alpha = 0.35f))
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = palette.gold,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "YASEEN EDITX",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                color = palette.gold,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Refined wordmark pairing the official creator identity text.
 */
@Composable
fun YaseenEditXWordmark(
    modifier: Modifier = Modifier,
    subtitle: String = "Official Creator Brand"
) {
    val palette = LocalStudioPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        YaseenEditXCreatorMark(size = 42.dp)
        Column {
            Text(
                text = CREATOR_BRAND_NAME,
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.5.sp),
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
