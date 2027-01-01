package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioIconBadge
import com.example.ui.components.StudioWallpaperBackdrop
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.BuiltInWallpaperCatalog
import com.example.ui.theme.BuiltInWallpaperSpec
import com.example.ui.theme.IconAccentStyle
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.ProEditorTheme
import com.example.ui.theme.StudioThemeCatalog
import com.example.ui.theme.StudioThemeSpec
import com.example.ui.theme.WallpaperSource
import com.example.ui.theme.resolveStudioPalette
import java.io.File

@Composable
fun ThemeAndWallpaperStudioSection(
    appearance: AppearancePreferences,
    onApplyTheme: (String) -> Unit,
    onSelectBuiltInWallpaper: (String) -> Unit,
    onImportWallpaperUri: (Uri) -> Unit,
    onUpdateWallpaperAdjustments: (opacity: Float?, blurDp: Float?, brightness: Float?, darkOverlay: Float?) -> Unit,
    onRemoveCustomWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit,
    onSaveAppearance: (AppearancePreferences) -> Unit,
    onResetAllDefaults: () -> Unit,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = true
) {
    val palette = LocalStudioPalette.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Themes, 1=Wallpaper, 2=Customize
    var pendingThemeId by remember(appearance.themeId) { mutableStateOf(appearance.themeId) }
    var draftAppearance by remember(appearance) { mutableStateOf(appearance) }
    var showFullscreenPreview by remember { mutableStateOf(false) }

    LaunchedEffect(appearance) {
        pendingThemeId = appearance.themeId
        draftAppearance = appearance
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportWallpaperUri(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportWallpaperUri(uri)
    }

    StudioCard(
        modifier = modifier.fillMaxWidth().testTag("theme_wallpaper_studio_card"),
        contentPadding = PaddingValues(14.dp)
    ) {
        // Header (tapping toggles expanded state)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .testTag("theme_studio_toggle_header")
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                StudioIconBadge(
                    icon = Icons.Default.Palette,
                    accent = palette.primary,
                    contentDescription = "Theme Studio",
                    size = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp
                )
                Column {
                    Text(
                        text = "Theme & Wallpaper Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${StudioThemeCatalog.byId(appearance.themeId).name} • ${BuiltInWallpaperCatalog.byId(appearance.builtinWallpaperId).let { if (appearance.wallpaperSource == WallpaperSource.CUSTOM_FILE.id) "Custom Wallpaper" else if (appearance.wallpaperSource == WallpaperSource.NONE.id) "Solid Backdrop" else it.name }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            StatusPill(
                label = if (expanded) "HIDE" else "OPEN",
                accent = if (expanded) palette.secondary else palette.gold
            )
        }

        if (!expanded) {
            return@StudioCard
        }

        Spacer(Modifier.height(12.dp))

        // Segmented Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.secondaryBackground.copy(alpha = 0.7f))
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StudioSubTabButton(
                label = "Themes",
                icon = Icons.Default.ColorLens,
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                modifier = Modifier.weight(1f).testTag("studio_tab_themes")
            )
            StudioSubTabButton(
                label = "Wallpaper",
                icon = Icons.Default.Wallpaper,
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                modifier = Modifier.weight(1f).testTag("studio_tab_wallpaper")
            )
            StudioSubTabButton(
                label = "Customize",
                icon = Icons.Default.Tune,
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                modifier = Modifier.weight(1f).testTag("studio_tab_customize")
            )
        }

        Spacer(Modifier.height(14.dp))

        when (activeTab) {
            0 -> ThemeStudioTab(
                activeThemeId = appearance.themeId,
                pendingThemeId = pendingThemeId,
                onSelectPending = { pendingThemeId = it },
                onApplyTheme = { onApplyTheme(pendingThemeId) }
            )
            1 -> WallpaperStudioTab(
                appearance = appearance,
                onSelectBuiltIn = onSelectBuiltInWallpaper,
                onPickFromGallery = {
                    galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onImportFile = {
                    filePicker.launch(arrayOf("image/*"))
                },
                onOpenFullscreenPreview = { showFullscreenPreview = true },
                onUpdateAdjustments = onUpdateWallpaperAdjustments,
                onRemoveCustom = onRemoveCustomWallpaper,
                onResetDefault = onResetWallpaper
            )
            2 -> AdvancedAppearanceTab(
                draft = draftAppearance,
                saved = appearance,
                onDraftChange = { draftAppearance = it },
                onApply = { onSaveAppearance(draftAppearance) },
                onResetAll = onResetAllDefaults
            )
        }
    }

    if (showFullscreenPreview) {
        WallpaperFullscreenPreviewDialog(
            appearance = appearance,
            onDismiss = { showFullscreenPreview = false },
            onApply = {
                onSaveAppearance(appearance)
                showFullscreenPreview = false
            }
        )
    }
}

@Composable
private fun StudioSubTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) palette.primary.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(0.9.dp, palette.primary.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.primary else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) palette.textPrimary else palette.textSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeStudioTab(
    activeThemeId: String,
    pendingThemeId: String,
    onSelectPending: (String) -> Unit,
    onApplyTheme: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val pendingSpec = StudioThemeCatalog.byId(pendingThemeId)
    val hasChange = pendingThemeId != activeThemeId

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Live mini preview banner for the currently highlighted theme
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(pendingSpec.background, pendingSpec.cardSurface, pendingSpec.secondaryBackground)
                    )
                )
                .border(1.dp, pendingSpec.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PREVIEWING • ${pendingSpec.name.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = pendingSpec.goldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = pendingSpec.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = pendingSpec.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColorDot(pendingSpec.background, border = Color.White.copy(0.28f))
                    ColorDot(pendingSpec.cardSurface, border = Color.White.copy(0.22f))
                    ColorDot(pendingSpec.primaryAccent)
                    ColorDot(pendingSpec.secondaryAccent)
                    ColorDot(pendingSpec.goldAccent)
                }
            }
        }

        // 2-column grid of all 8 themes
        val rows = remember { StudioThemeCatalog.themes.chunked(2) }
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { spec ->
                    ThemePreviewCard(
                        spec = spec,
                        isSelected = spec.id == pendingThemeId,
                        isActive = spec.id == activeThemeId,
                        onClick = { onSelectPending(spec.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        GradientActionButton(
            text = if (hasChange) "Apply ${pendingSpec.name}" else "${pendingSpec.name} Active",
            icon = Icons.Default.Check,
            enabled = hasChange,
            onClick = onApplyTheme,
            modifier = Modifier.fillMaxWidth(),
            testTag = "apply_theme_button"
        )
        Text(
            text = "Themes persist automatically and apply across every studio screen.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun ThemePreviewCard(
    spec: StudioThemeSpec,
    isSelected: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .testTag("theme_card_${spec.id}")
            .clickable(onClick = onClick),
        shape = shape,
        color = spec.background,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 0.9.dp,
            color = if (isSelected) spec.primaryAccent else spec.border
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Mini app preview canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(spec.background, spec.cardSurface)
                        )
                    )
                    .border(0.6.dp, spec.borderSubtle, RoundedCornerShape(9.dp))
                    .padding(7.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(spec.textPrimary.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(spec.primaryAccent, spec.secondaryAccent))
                                )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(spec.cardHigh)
                                .border(0.5.dp, spec.border, RoundedCornerShape(5.dp))
                        )
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(spec.primaryAccent.copy(alpha = 0.85f))
                        )
                    }
                }
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(4.dp))
                            .background(spec.goldAccent)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF10121A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = spec.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected theme",
                        tint = spec.primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = spec.tagline,
                style = MaterialTheme.typography.labelSmall,
                color = spec.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WallpaperStudioTab(
    appearance: AppearancePreferences,
    onSelectBuiltIn: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    onImportFile: () -> Unit,
    onOpenFullscreenPreview: () -> Unit,
    onUpdateAdjustments: (opacity: Float?, blurDp: Float?, brightness: Float?, darkOverlay: Float?) -> Unit,
    onRemoveCustom: () -> Unit,
    onResetDefault: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val source = WallpaperSource.fromId(appearance.wallpaperSource)
    val hasCustomFile = appearance.customWallpaperPath.isNotBlank() && File(appearance.customWallpaperPath).exists()
    val activeBuiltIn = BuiltInWallpaperCatalog.byId(appearance.builtinWallpaperId)

    // Keep local slider values smooth while dragging
    var opacity by remember(appearance.wallpaperOpacity) { mutableStateOf(appearance.wallpaperOpacity) }
    var blurDp by remember(appearance.wallpaperBlurDp) { mutableStateOf(appearance.wallpaperBlurDp) }
    var brightness by remember(appearance.wallpaperBrightness) { mutableStateOf(appearance.wallpaperBrightness) }
    var darkOverlay by remember(appearance.wallpaperDarkOverlay) { mutableStateOf(appearance.wallpaperDarkOverlay) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Active wallpaper live thumbnail + fullscreen preview trigger
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                .testTag("wallpaper_fullscreen_preview_button")
                .clickable(onClick = onOpenFullscreenPreview)
        ) {
            StudioWallpaperBackdrop(
                appearance = appearance.copy(
                    wallpaperOpacity = opacity,
                    wallpaperBlurDp = blurDp,
                    wallpaperBrightness = brightness,
                    wallpaperDarkOverlay = darkOverlay
                )
            )
            // Sample glass overlay pill to judge readability
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(50),
                color = palette.cardSurface,
                border = BorderStroke(0.8.dp, palette.border)
            ) {
                Text(
                    text = when (source) {
                        WallpaperSource.CUSTOM_FILE -> "Custom Device Image"
                        WallpaperSource.NONE -> "No Wallpaper (Theme Solid)"
                        WallpaperSource.BUILTIN -> activeBuiltIn.name
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = palette.secondaryBackground.copy(alpha = 0.85f),
                border = BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.Fullscreen, contentDescription = "Full-screen preview", tint = palette.primary, modifier = Modifier.size(16.dp))
                    Text("Full Preview", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                }
            }
        }

        // Gallery & File import buttons (play-policy zero-permission pickers)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPickFromGallery,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("wallpaper_pick_gallery_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onImportFile,
                border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.secondary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("wallpaper_import_file_button")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import File", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Built-in premium wallpaper gallery
        Text(
            text = "Built-in Premium Wallpapers",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(BuiltInWallpaperCatalog.wallpapers, key = { it.id }) { wp ->
                val isSelected = source == WallpaperSource.BUILTIN && appearance.builtinWallpaperId == wp.id
                BuiltInWallpaperThumbnail(
                    spec = wp,
                    isSelected = isSelected,
                    onClick = { onSelectBuiltIn(wp.id) },
                    context = context
                )
            }
        }

        // Real adjustment sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.secondaryBackground.copy(alpha = 0.55f))
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EditorSliderRow(
                label = "Wallpaper Opacity",
                value = opacity,
                valueRange = 0f..1f,
                valueLabel = "${(opacity * 100).toInt()}%",
                onValueChange = { opacity = it },
                onValueChangeFinished = { onUpdateAdjustments(opacity, null, null, null) },
                accent = palette.primary
            )
            EditorSliderRow(
                label = "Background Blur",
                value = blurDp,
                valueRange = 0f..28f,
                valueLabel = "${blurDp.toInt()} dp",
                onValueChange = { blurDp = it },
                onValueChangeFinished = { onUpdateAdjustments(null, blurDp, null, null) },
                accent = palette.secondary
            )
            EditorSliderRow(
                label = "Wallpaper Brightness",
                value = brightness,
                valueRange = 0.35f..1.35f,
                valueLabel = "${(brightness * 100).toInt()}%",
                onValueChange = { brightness = it },
                onValueChangeFinished = { onUpdateAdjustments(null, null, brightness, null) },
                accent = palette.gold
            )
            EditorSliderRow(
                label = "Dark Overlay Scrim",
                value = darkOverlay,
                valueRange = 0f..0.85f,
                valueLabel = "${(darkOverlay * 100).toInt()}%",
                onValueChange = { darkOverlay = it },
                onValueChangeFinished = { onUpdateAdjustments(null, null, null, darkOverlay) },
                accent = palette.primary
            )
        }

        // Remove custom / Reset default controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRemoveCustom,
                enabled = hasCustomFile || source == WallpaperSource.CUSTOM_FILE,
                border = BorderStroke(0.9.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = palette.textPrimary,
                    disabledContentColor = palette.textTertiary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("wallpaper_remove_custom_button")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Remove Custom", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onResetDefault,
                border = BorderStroke(0.9.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.secondary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("wallpaper_reset_default_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Reset Default", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BuiltInWallpaperThumbnail(
    spec: BuiltInWallpaperSpec,
    isSelected: Boolean,
    onClick: () -> Unit,
    context: android.content.Context
) {
    val palette = LocalStudioPalette.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(shape)
            .testTag("builtin_wp_${spec.id}")
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.76f)
                .clip(shape)
                .border(
                    width = if (isSelected) 2.dp else 0.8.dp,
                    color = if (isSelected) palette.primary else palette.border,
                    shape = shape
                )
        ) {
            if (spec.drawableRes != null) {
                val req = remember(context, spec.drawableRes) {
                    ImageRequest.Builder(context)
                        .data(spec.drawableRes)
                        .size(220)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = spec.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(spec.gradientColors))
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(palette.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = palette.onPrimary, modifier = Modifier.size(13.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = spec.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) palette.primary else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AdvancedAppearanceTab(
    draft: AppearancePreferences,
    saved: AppearancePreferences,
    onDraftChange: (AppearancePreferences) -> Unit,
    onApply: () -> Unit,
    onResetAll: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val draftPalette = remember(draft) { resolveStudioPalette(draft) }
    val hasChanges = draft != saved

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Live Draft Preview Card wrapped in draft ProEditorTheme
        ProEditorTheme(appearance = draft) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(draftPalette.cardCornerRadiusDp.dp))
                    .border(1.dp, draftPalette.primary.copy(alpha = 0.45f), RoundedCornerShape(draftPalette.cardCornerRadiusDp.dp))
            ) {
                StudioWallpaperBackdrop(
                    appearance = draft,
                    modifier = Modifier.matchParentSize()
                )
                Column(modifier = Modifier.padding(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(draftPalette.cardCornerRadiusDp.dp),
                        color = draftPalette.cardSurface,
                        border = BorderStroke(0.9.dp, draftPalette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                StudioIconBadge(
                                    icon = Icons.Default.AutoAwesome,
                                    accent = draftPalette.primary,
                                    size = 38.dp,
                                    iconSize = 19.dp
                                )
                                Column {
                                    Text(
                                        text = "Live Appearance Preview",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = draftPalette.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${draftPalette.iconAccentStyle.label} • ${draft.cardCornerRadiusDp.toInt()}dp radius",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = draftPalette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            StatusPill(label = "DRAFT", accent = draftPalette.secondary)
                        }
                    }
                }
            }
        }

        // Main Accent Color Swatches
        Text("Main Accent Color", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(StudioThemeCatalog.accentSwatches) { idx, (label, hex) ->
                val selected = (draft.customPrimaryHex ?: draftPalette.theme.primaryAccent.value.toLong()) == hex ||
                    (draft.customPrimaryHex == null && StudioThemeCatalog.byId(draft.themeId).primaryAccent == Color(hex.toInt() or 0xFF000000.toInt()))
                AccentSwatchChip(
                    label = label,
                    color = Color(hex.toInt() or 0xFF000000.toInt()),
                    selected = draft.customPrimaryHex == hex || (draft.customPrimaryHex == null && selected),
                    onClick = { onDraftChange(draft.copy(customPrimaryHex = hex)) },
                    testTag = "accent_primary_$idx"
                )
            }
        }

        // Secondary Accent Color Swatches
        Text("Secondary Accent Color", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(StudioThemeCatalog.accentSwatches) { idx, (label, hex) ->
                val isBaseMatch = draft.customSecondaryHex == null &&
                    StudioThemeCatalog.byId(draft.themeId).secondaryAccent == Color(hex.toInt() or 0xFF000000.toInt())
                AccentSwatchChip(
                    label = label,
                    color = Color(hex.toInt() or 0xFF000000.toInt()),
                    selected = draft.customSecondaryHex == hex || isBaseMatch,
                    onClick = { onDraftChange(draft.copy(customSecondaryHex = hex)) },
                    testTag = "accent_secondary_$idx"
                )
            }
        }

        // Appearance sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.secondaryBackground.copy(alpha = 0.55f))
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EditorSliderRow(
                label = "Card Transparency",
                value = draft.cardTransparency,
                valueRange = 0.35f..1.0f,
                valueLabel = "${(draft.cardTransparency * 100).toInt()}%",
                onValueChange = { onDraftChange(draft.copy(cardTransparency = it)) },
                accent = palette.primary
            )
            EditorSliderRow(
                label = "Wallpaper Blur",
                value = draft.wallpaperBlurDp,
                valueRange = 0f..28f,
                valueLabel = "${draft.wallpaperBlurDp.toInt()} dp",
                onValueChange = { onDraftChange(draft.copy(wallpaperBlurDp = it)) },
                accent = palette.secondary
            )
            EditorSliderRow(
                label = "Interface Brightness",
                value = draft.interfaceBrightness,
                valueRange = 0.78f..1.18f,
                valueLabel = "${(draft.interfaceBrightness * 100).toInt()}%",
                onValueChange = { onDraftChange(draft.copy(interfaceBrightness = it)) },
                accent = palette.gold
            )
            EditorSliderRow(
                label = "Rounded Card Radius",
                value = draft.cardCornerRadiusDp,
                valueRange = 8f..28f,
                valueLabel = "${draft.cardCornerRadiusDp.toInt()} dp",
                onValueChange = { onDraftChange(draft.copy(cardCornerRadiusDp = it)) },
                accent = palette.primary
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Background Gradient Glow", color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text("Deep navy gradient and subtle royal ambient glow", color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = draft.backgroundGradientEnabled,
                    onCheckedChange = { onDraftChange(draft.copy(backgroundGradientEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.primary, checkedThumbColor = palette.onPrimary),
                    modifier = Modifier.testTag("appearance_gradient_switch")
                )
            }
        }

        // Icon Accent Style cards
        Text("Icon Accent Style", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconAccentStyle.entries.forEach { style ->
                val selected = draft.iconAccentStyle == style.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("icon_style_${style.id}")
                        .clickable { onDraftChange(draft.copy(iconAccentStyle = style.id)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.primary.copy(alpha = 0.16f) else palette.cardHigh.copy(alpha = 0.45f),
                    border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) palette.primary else palette.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProEditorTheme(appearance = draft.copy(iconAccentStyle = style.id)) {
                            StudioIconBadge(
                                icon = Icons.Default.Image,
                                accent = draftPalette.primary,
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = 10.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(style.label, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                            Text(style.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = palette.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Apply + Reset actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onResetAll,
                border = BorderStroke(0.9.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp).testTag("reset_appearance_defaults_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = "Reset all", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
            GradientActionButton(
                text = if (hasChanges) "Apply Appearance" else "Appearance Saved",
                icon = Icons.Default.Check,
                enabled = hasChanges,
                onClick = onApply,
                modifier = Modifier.weight(1f),
                testTag = "apply_appearance_button"
            )
        }
    }
}

@Composable
private fun AccentSwatchChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalStudioPalette.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) palette.textPrimary else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected $label",
                    tint = Color(0xFF0E101C),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.textPrimary else palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ColorDot(color: Color, border: Color = Color.Transparent) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(color)
            .border(0.8.dp, border, CircleShape)
    )
}

@Composable
private fun WallpaperFullscreenPreviewDialog(
    appearance: AppearancePreferences,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val palette = LocalStudioPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("wallpaper_fullscreen_dialog")
        ) {
            StudioWallpaperBackdrop(appearance = appearance)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = "LIVE WALLPAPER PREVIEW", accent = palette.gold)
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.secondaryBackground.copy(alpha = 0.72f))
                            .testTag("wallpaper_preview_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview", tint = palette.textPrimary)
                    }
                }

                // Sample UI card overlay showing exact readability over wallpaper
                StudioCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioIconBadge(
                            icon = Icons.Default.AutoAwesome,
                            accent = palette.primary,
                            size = 44.dp,
                            iconSize = 22.dp
                        )
                        Column {
                            Text(
                                text = "Pro Editor Studio",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Previewing clarity across cards, text & buttons",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GradientActionButton(
                        text = "Keep This Wallpaper",
                        icon = Icons.Default.Check,
                        onClick = onApply,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "wallpaper_preview_keep_button"
                    )
                }
            }
        }
    }
}
