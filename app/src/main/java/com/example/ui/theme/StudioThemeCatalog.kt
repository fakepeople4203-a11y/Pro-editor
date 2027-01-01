package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import com.example.R

enum class IconAccentStyle(val id: String, val label: String, val subtitle: String) {
    FILLED_GLOW("filled_glow", "Filled Glow", "Soft luminous tint behind icons"),
    OUTLINED_MINIMAL("outlined_minimal", "Minimal Outline", "Clean hairline border containers"),
    DUOTONE_GRADIENT("duotone_gradient", "Duotone Gradient", "Primary-to-secondary icon badges");

    companion object {
        fun fromId(id: String?): IconAccentStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FILLED_GLOW
    }
}

enum class WallpaperSource(val id: String) {
    NONE("none"),
    BUILTIN("builtin"),
    CUSTOM_FILE("custom_file");

    companion object {
        fun fromId(id: String?): WallpaperSource =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BUILTIN
    }
}

data class StudioThemeSpec(
    val id: String,
    val name: String,
    val tagline: String,
    val background: Color,
    val secondaryBackground: Color,
    val cardSurface: Color,
    val cardHigh: Color,
    val border: Color,
    val borderSubtle: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val goldAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val defaultWallpaperId: String
)

data class BuiltInWallpaperSpec(
    val id: String,
    val name: String,
    val category: String,
    @param:DrawableRes val drawableRes: Int? = null,
    val gradientColors: List<Color>
)

/**
 * Full persistent appearance configuration for Pro Editor Theme Studio & Custom Wallpaper System.
 */
data class AppearancePreferences(
    val themeId: String = StudioThemeCatalog.DEFAULT_THEME_ID,
    val customPrimaryHex: Long? = null,
    val customSecondaryHex: Long? = null,
    val cardTransparency: Float = 0.72f,        // 0.35f..1.0f (frosted Liquid Glass card alpha)
    val backgroundGradientEnabled: Boolean = true,
    val cardCornerRadiusDp: Float = 18f,        // 8f..28f
    val interfaceBrightness: Float = 1.0f,      // 0.78f..1.18f
    val iconAccentStyle: String = IconAccentStyle.FILLED_GLOW.id,
    val wallpaperSource: String = WallpaperSource.BUILTIN.id,
    val builtinWallpaperId: String = BuiltInWallpaperCatalog.DEFAULT_WALLPAPER_ID,
    val customWallpaperPath: String = "",
    val wallpaperOpacity: Float = 0.58f,        // 0f..1f
    val wallpaperBlurDp: Float = 0f,            // 0f..28f
    val wallpaperBrightness: Float = 0.88f,     // 0.35f..1.35f
    val wallpaperDarkOverlay: Float = 0.48f     // 0f..0.85f
)

data class StudioResolvedPalette(
    val theme: StudioThemeSpec,
    val background: Color,
    val secondaryBackground: Color,
    val cardSurface: Color,
    val cardSurfaceSolid: Color,
    val cardHigh: Color,
    val border: Color,
    val borderSubtle: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val gold: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val gradientTop: Color,
    val gradientBottom: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val cardCornerRadiusDp: Float,
    val iconAccentStyle: IconAccentStyle
)

object StudioThemeCatalog {
    const val DEFAULT_THEME_ID = "midnight_violet"

    val themes: List<StudioThemeSpec> = listOf(
        StudioThemeSpec(
            id = "midnight_violet",
            name = "Midnight Violet",
            tagline = "Deep Midnight Purple, Violet & Silver",
            background = Color(0xFF0E0B1E),
            secondaryBackground = Color(0xFF090714),
            cardSurface = Color(0xFF1D1838),
            cardHigh = Color(0xFF28214A),
            border = Color(0xFF473E76),
            borderSubtle = Color(0xFF2E2852),
            primaryAccent = Color(0xFFA78BFA),
            secondaryAccent = Color(0xFF67DCEB),
            goldAccent = Color(0xFFE7D4A5),
            textPrimary = Color(0xFFF5F3FF),
            textSecondary = Color(0xFFB3B0C9),
            defaultWallpaperId = "wp_midnight_violet"
        ),
        StudioThemeSpec(
            id = "ocean_blue",
            name = "Ocean Blue",
            tagline = "Abyssal Navy & Sapphire Glow",
            background = Color(0xFF0B1628),
            secondaryBackground = Color(0xFF07101E),
            cardSurface = Color(0xFF162A45),
            cardHigh = Color(0xFF1E3759),
            border = Color(0xFF2C4D75),
            borderSubtle = Color(0xFF1E3554),
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFF67E8F9),
            goldAccent = Color(0xFFE2D9C5),
            textPrimary = Color(0xFFF0F9FF),
            textSecondary = Color(0xFF9EB4CA),
            defaultWallpaperId = "wp_ocean_aura"
        ),
        StudioThemeSpec(
            id = "emerald_forest",
            name = "Emerald Forest",
            tagline = "Obsidian Pine & Champagne Mist",
            background = Color(0xFF0B1D18),
            secondaryBackground = Color(0xFF071410),
            cardSurface = Color(0xFF16332A),
            cardHigh = Color(0xFF1E4237),
            border = Color(0xFF2B594B),
            borderSubtle = Color(0xFF1D3E34),
            primaryAccent = Color(0xFF34D399),
            secondaryAccent = Color(0xFF6EE7B7),
            goldAccent = Color(0xFFE5D29A),
            textPrimary = Color(0xFFECFDF5),
            textSecondary = Color(0xFF9CB8AE),
            defaultWallpaperId = "wp_emerald_silk"
        ),
        StudioThemeSpec(
            id = "rose_gold",
            name = "Rose Gold",
            tagline = "Espresso Plum & Brushed Blush",
            background = Color(0xFF1E1418),
            secondaryBackground = Color(0xFF150D10),
            cardSurface = Color(0xFF312026),
            cardHigh = Color(0xFF3E2931),
            border = Color(0xFF563A44),
            borderSubtle = Color(0xFF3B282F),
            primaryAccent = Color(0xFFF0A6A6),
            secondaryAccent = Color(0xFFE7C1A5),
            goldAccent = Color(0xFFF0D3B8),
            textPrimary = Color(0xFFFFF5F5),
            textSecondary = Color(0xFFC2AAB1),
            defaultWallpaperId = "wp_rose_velvet"
        ),
        StudioThemeSpec(
            id = "cosmic_purple",
            name = "Cosmic Purple",
            tagline = "Obsidian Indigo & Nebula Bloom",
            background = Color(0xFF140D24),
            secondaryBackground = Color(0xFF0D0819),
            cardSurface = Color(0xFF261842),
            cardHigh = Color(0xFF322154),
            border = Color(0xFF493275),
            borderSubtle = Color(0xFF312150),
            primaryAccent = Color(0xFFC084FC),
            secondaryAccent = Color(0xFF818CF8),
            goldAccent = Color(0xFFF0D4A8),
            textPrimary = Color(0xFFF8F5FF),
            textSecondary = Color(0xFFB5A9CC),
            defaultWallpaperId = "wp_cosmic_nebula"
        ),
        StudioThemeSpec(
            id = "diamond_dark",
            name = "Diamond Dark",
            tagline = "Graphite Crystal & Ice Silver",
            background = Color(0xFF0C0E14),
            secondaryBackground = Color(0xFF07080C),
            cardSurface = Color(0xFF1A1E29),
            cardHigh = Color(0xFF242938),
            border = Color(0xFF343B50),
            borderSubtle = Color(0xFF242936),
            primaryAccent = Color(0xFFE2E8F0),
            secondaryAccent = Color(0xFF93C5FD),
            goldAccent = Color(0xFFD8C79B),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF9FA7B5),
            defaultWallpaperId = "wp_diamond_aurora"
        ),
        StudioThemeSpec(
            id = "arctic_cyan",
            name = "Arctic Cyan",
            tagline = "Glacial Slate & Luminous Frost",
            background = Color(0xFF0A191E),
            secondaryBackground = Color(0xFF061114),
            cardSurface = Color(0xFF142F38),
            cardHigh = Color(0xFF1D3E49),
            border = Color(0xFF2B5664),
            borderSubtle = Color(0xFF1B3A44),
            primaryAccent = Color(0xFF22D3EE),
            secondaryAccent = Color(0xFFA5F3FC),
            goldAccent = Color(0xFFE5DEC9),
            textPrimary = Color(0xFFECFEFF),
            textSecondary = Color(0xFF97B8C2),
            defaultWallpaperId = "wp_arctic_frost"
        ),
        StudioThemeSpec(
            id = "minimal_premium",
            name = "Minimal Premium",
            tagline = "Matte Slate & Quiet Champagne",
            background = Color(0xFF121316),
            secondaryBackground = Color(0xFF0C0D10),
            cardSurface = Color(0xFF1F2126),
            cardHigh = Color(0xFF292C33),
            border = Color(0xFF3A3E47),
            borderSubtle = Color(0xFF292C33),
            primaryAccent = Color(0xFFE7D4A5),
            secondaryAccent = Color(0xFFCBD5E1),
            goldAccent = Color(0xFFE7D4A5),
            textPrimary = Color(0xFFF7F6F3),
            textSecondary = Color(0xFFA4A6B0),
            defaultWallpaperId = "wp_minimal_slate"
        )
    )

    val accentSwatches: List<Pair<String, Long>> = listOf(
        "Lavender" to 0xFFA78BFA,
        "Ice Cyan" to 0xFF67DCEB,
        "Gold" to 0xFFE7D4A5,
        "Ocean" to 0xFF38BDF8,
        "Emerald" to 0xFF34D399,
        "Rose Gold" to 0xFFF0A6A6,
        "Orchid" to 0xFFC084FC,
        "Diamond" to 0xFFE2E8F0,
        "Arctic" to 0xFF22D3EE
    )

    fun byId(id: String?): StudioThemeSpec =
        themes.firstOrNull { it.id == id } ?: themes.first()
}

object BuiltInWallpaperCatalog {
    const val DEFAULT_WALLPAPER_ID = "wp_midnight_violet"

    val wallpapers: List<BuiltInWallpaperSpec> = listOf(
        BuiltInWallpaperSpec(
            id = "wp_midnight_violet",
            name = "Midnight Silk",
            category = "Signature",
            drawableRes = R.drawable.img_wp_midnight_violet_1798619536832,
            gradientColors = listOf(Color(0xFF101426), Color(0xFF24233D), Color(0xFFA78BFA))
        ),
        BuiltInWallpaperSpec(
            id = "wp_ocean_aura",
            name = "Ocean Aura",
            category = "Ocean",
            drawableRes = R.drawable.img_wp_ocean_aura_1798619537755,
            gradientColors = listOf(Color(0xFF0B1628), Color(0xFF162A45), Color(0xFF38BDF8))
        ),
        BuiltInWallpaperSpec(
            id = "wp_emerald_silk",
            name = "Emerald Silk",
            category = "Nature",
            drawableRes = R.drawable.img_wp_emerald_silk_1798619536459,
            gradientColors = listOf(Color(0xFF0B1D18), Color(0xFF16332A), Color(0xFF34D399))
        ),
        BuiltInWallpaperSpec(
            id = "wp_rose_velvet",
            name = "Rose Velvet",
            category = "Luxury",
            drawableRes = R.drawable.img_wp_rose_velvet_1798619537014,
            gradientColors = listOf(Color(0xFF1E1418), Color(0xFF312026), Color(0xFFF0A6A6))
        ),
        BuiltInWallpaperSpec(
            id = "wp_cosmic_nebula",
            name = "Cosmic Nebula",
            category = "Cosmic",
            drawableRes = R.drawable.img_wp_cosmic_nebula_1798619537359,
            gradientColors = listOf(Color(0xFF140D24), Color(0xFF261842), Color(0xFFC084FC))
        ),
        BuiltInWallpaperSpec(
            id = "wp_diamond_aurora",
            name = "Diamond Prism",
            category = "Minimal",
            drawableRes = null,
            gradientColors = listOf(Color(0xFF0C0E14), Color(0xFF1A2233), Color(0xFF334155))
        ),
        BuiltInWallpaperSpec(
            id = "wp_arctic_frost",
            name = "Arctic Frost",
            category = "Cool",
            drawableRes = null,
            gradientColors = listOf(Color(0xFF0A191E), Color(0xFF143642), Color(0xFF22D3EE))
        ),
        BuiltInWallpaperSpec(
            id = "wp_minimal_slate",
            name = "Minimal Matte",
            category = "Minimal",
            drawableRes = null,
            gradientColors = listOf(Color(0xFF121316), Color(0xFF1F2126), Color(0xFF2F323A))
        )
    )

    fun byId(id: String?): BuiltInWallpaperSpec =
        wallpapers.firstOrNull { it.id == id } ?: wallpapers.first()
}

private fun scaleColorBrightness(color: Color, factor: Float): Color {
    val safe = factor.coerceIn(0.65f, 1.35f)
    return Color(
        red = (color.red * safe).coerceIn(0f, 1f),
        green = (color.green * safe).coerceIn(0f, 1f),
        blue = (color.blue * safe).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

fun resolveStudioPalette(appearance: AppearancePreferences): StudioResolvedPalette {
    val base = StudioThemeCatalog.byId(appearance.themeId)
    val brightness = appearance.interfaceBrightness.coerceIn(0.78f, 1.18f)
    val cardAlpha = appearance.cardTransparency.coerceIn(0.35f, 1.0f)
    val bg = scaleColorBrightness(base.background, brightness)
    val secBg = scaleColorBrightness(base.secondaryBackground, brightness)
    val cardSolid = scaleColorBrightness(base.cardSurface, brightness)
    val cardHigh = scaleColorBrightness(base.cardHigh, brightness)

    val primary = appearance.customPrimaryHex?.let { Color(it.toInt() or 0xFF000000.toInt()) } ?: base.primaryAccent
    val secondary = appearance.customSecondaryHex?.let { Color(it.toInt() or 0xFF000000.toInt()) } ?: base.secondaryAccent
    val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF0E101C) else Color(0xFFF5F3FF)

    val primaryContainerInt = ColorUtils.blendARGB(
        android.graphics.Color.argb(255, (cardSolid.red * 255).toInt(), (cardSolid.green * 255).toInt(), (cardSolid.blue * 255).toInt()),
        android.graphics.Color.argb(255, (primary.red * 255).toInt(), (primary.green * 255).toInt(), (primary.blue * 255).toInt()),
        0.22f
    )

    return StudioResolvedPalette(
        theme = base,
        background = bg,
        secondaryBackground = secBg,
        cardSurface = cardSolid.copy(alpha = cardAlpha),
        cardSurfaceSolid = cardSolid,
        cardHigh = cardHigh.copy(alpha = (cardAlpha + 0.08f).coerceAtMost(1f)),
        border = base.border.copy(alpha = 0.85f),
        borderSubtle = base.borderSubtle.copy(alpha = 0.7f),
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = Color(primaryContainerInt),
        secondary = secondary,
        gold = base.goldAccent,
        textPrimary = base.textPrimary,
        textSecondary = base.textSecondary,
        textTertiary = base.textSecondary.copy(alpha = 0.78f),
        gradientTop = if (appearance.backgroundGradientEnabled) {
            Color(
                ColorUtils.blendARGB(
                    android.graphics.Color.argb(255, (bg.red * 255).toInt(), (bg.green * 255).toInt(), (bg.blue * 255).toInt()),
                    android.graphics.Color.argb(255, (cardSolid.red * 255).toInt(), (cardSolid.green * 255).toInt(), (cardSolid.blue * 255).toInt()),
                    0.55f
                )
            )
        } else bg,
        gradientBottom = if (appearance.backgroundGradientEnabled) secBg else bg,
        glowPrimary = primary.copy(alpha = if (appearance.backgroundGradientEnabled) 0.14f else 0f),
        glowSecondary = secondary.copy(alpha = if (appearance.backgroundGradientEnabled) 0.10f else 0f),
        cardCornerRadiusDp = appearance.cardCornerRadiusDp.coerceIn(8f, 28f),
        iconAccentStyle = IconAccentStyle.fromId(appearance.iconAccentStyle)
    )
}
