package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.WallpaperBlurFallback
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.BuiltInWallpaperCatalog
import com.example.ui.theme.IconAccentStyle
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.WallpaperSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Global layered backdrop rendered behind supported app screens.
 * Supports:
 *  - Solid theme background or subtle royal gradient + radial glows
 *  - Built-in generated drawable wallpapers & procedural gradient wallpapers
 *  - Custom imported portrait/landscape wallpapers from device storage
 *  - Live opacity, blur (API 31+ RenderEffect & API 24-30 fallback), brightness & dark overlay
 */
@Composable
fun StudioWallpaperBackdrop(
    appearance: AppearancePreferences,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val source = WallpaperSource.fromId(appearance.wallpaperSource)
    val opacity = appearance.wallpaperOpacity.coerceIn(0f, 1f)
    val blurDp = appearance.wallpaperBlurDp.coerceIn(0f, 28f)
    val brightness = appearance.wallpaperBrightness.coerceIn(0.35f, 1.35f)
    val darkOverlay = appearance.wallpaperDarkOverlay.coerceIn(0f, 0.85f)

    val brightnessFilter = remember(brightness) {
        val matrix = ColorMatrix(
            floatArrayOf(
                brightness, 0f, 0f, 0f, 0f,
                0f, brightness, 0f, 0f, 0f,
                0f, 0f, brightness, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ColorFilter.colorMatrix(matrix)
    }

    val useLegacyBlur = Build.VERSION.SDK_INT < Build.VERSION_CODES.S && blurDp > 0.5f
    val customFile = remember(appearance.customWallpaperPath) {
        appearance.customWallpaperPath.takeIf { it.isNotBlank() }?.let { File(it) }
    }
    val hasValidCustomFile = source == WallpaperSource.CUSTOM_FILE && customFile != null && customFile.exists()
    val builtInSpec = remember(appearance.builtinWallpaperId) {
        BuiltInWallpaperCatalog.byId(appearance.builtinWallpaperId)
    }

    // API 24-30 blurred bitmap cache
    var legacyBlurredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val blurBucket = (blurDp / 2f).toInt()
    val blurCacheKey = remember(source, appearance.builtinWallpaperId, appearance.customWallpaperPath, blurBucket, useLegacyBlur) {
        if (!useLegacyBlur) "" else "${source.id}|${appearance.builtinWallpaperId}|${appearance.customWallpaperPath}|$blurBucket"
    }

    LaunchedEffect(blurCacheKey) {
        if (!useLegacyBlur) {
            legacyBlurredBitmap?.let { if (!it.isRecycled) it.recycle() }
            legacyBlurredBitmap = null
            return@LaunchedEffect
        }
        val next = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = 2
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val raw = when {
                    hasValidCustomFile && customFile != null -> BitmapFactory.decodeFile(customFile.absolutePath, opts)
                    source == WallpaperSource.BUILTIN && builtInSpec.drawableRes != null ->
                        BitmapFactory.decodeResource(context.resources, builtInSpec.drawableRes, opts)
                    else -> null
                } ?: return@runCatching null
                val blurred = WallpaperBlurFallback.blurDownscaled(raw, blurDp)
                if (blurred !== raw && !raw.isRecycled) raw.recycle()
                blurred
            }.getOrNull()
        }
        val prev = legacyBlurredBitmap
        legacyBlurredBitmap = next
        if (prev != null && prev !== next && !prev.isRecycled) prev.recycle()
    }

    DisposableEffect(Unit) {
        onDispose {
            legacyBlurredBitmap?.let { if (!it.isRecycled) it.recycle() }
            legacyBlurredBitmap = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Base theme background / gradient layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (appearance.backgroundGradientEnabled) {
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.gradientTop,
                                palette.background,
                                palette.gradientBottom
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(palette.background, palette.background))
                    }
                )
        )

        // 2. Subtle ambient radial glows when gradient mode is enabled
        if (appearance.backgroundGradientEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(palette.glowPrimary, Color.Transparent),
                            center = Offset(0.18f * 1000f, 0.14f * 1000f),
                            radius = 900f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(palette.glowSecondary, Color.Transparent),
                            center = Offset(0.92f * 1000f, 0.85f * 1200f),
                            radius = 850f
                        )
                    )
            )
        }

        // 3. Active wallpaper image or procedural gradient
        if (source != WallpaperSource.NONE && opacity > 0.01f) {
            val renderEffectModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.5f) {
                Modifier.blur(blurDp.dp)
            } else {
                Modifier
            }
            val commonWallpaperModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = opacity
                    // Slight overscan when blurred so edges never show pale borders
                    val s = if (blurDp > 0.5f) 1.06f else 1f
                    scaleX = s
                    scaleY = s
                }
                .then(renderEffectModifier)

            if (useLegacyBlur && legacyBlurredBitmap != null && !legacyBlurredBitmap!!.isRecycled) {
                Image(
                    bitmap = legacyBlurredBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = brightnessFilter,
                    modifier = commonWallpaperModifier
                )
            } else if (hasValidCustomFile && customFile != null) {
                val request = remember(context, customFile.absolutePath, customFile.lastModified()) {
                    ImageRequest.Builder(context)
                        .data(customFile)
                        .precision(Precision.INEXACT)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = brightnessFilter,
                    modifier = commonWallpaperModifier
                )
            } else if (source == WallpaperSource.BUILTIN) {
                val drawableRes = builtInSpec.drawableRes
                if (drawableRes != null) {
                    val request = remember(context, drawableRes) {
                        ImageRequest.Builder(context)
                            .data(drawableRes)
                            .precision(Precision.INEXACT)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = brightnessFilter,
                        modifier = commonWallpaperModifier
                    )
                } else {
                    val adjusted = remember(builtInSpec.gradientColors, brightness) {
                        builtInSpec.gradientColors.map { c ->
                            Color(
                                red = (c.red * brightness).coerceIn(0f, 1f),
                                green = (c.green * brightness).coerceIn(0f, 1f),
                                blue = (c.blue * brightness).coerceIn(0f, 1f),
                                alpha = 1f
                            )
                        }
                    }
                    Box(
                        modifier = commonWallpaperModifier.background(
                            Brush.linearGradient(colors = adjusted)
                        )
                    )
                }
            }
        }

        // 4. Dark overlay scrim so UI text & controls remain effortlessly legible
        if (darkOverlay > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = darkOverlay))
            )
        }
    }
}

/**
 * Refined icon container whose styling updates live based on the selected Icon Accent Style:
 * Filled Glow, Minimal Outline, or Duotone Gradient.
 */
@Composable
fun StudioIconBadge(
    icon: ImageVector,
    accent: Color,
    contentDescription: String? = null,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    when (palette.iconAccentStyle) {
        IconAccentStyle.FILLED_GLOW -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.10f))
                        )
                    )
                    .border(0.9.dp, accent.copy(alpha = 0.36f), shape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = accent,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
        IconAccentStyle.OUTLINED_MINIMAL -> {
            Surface(
                modifier = modifier.size(size),
                shape = shape,
                color = palette.cardHigh.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = accent,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
        IconAccentStyle.DUOTONE_GRADIENT -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(palette.primary.copy(alpha = 0.85f), palette.secondary.copy(alpha = 0.80f))
                        )
                    )
                    .border(0.6.dp, Color.White.copy(alpha = 0.22f), shape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = palette.onPrimary,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
