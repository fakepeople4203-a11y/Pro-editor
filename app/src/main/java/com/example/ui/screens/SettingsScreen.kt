package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.PreviewQuality
import com.example.data.StorageUtils
import com.example.engine.ExportCodecSupport
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioAsyncAsset
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CharcoalOutlineSubtle
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsAndHelpScreen(
    isGuestMode: Boolean,
    watermarkEnabled: Boolean,
    autoSaveEnabled: Boolean,
    hapticsEnabled: Boolean = true,
    previewQualityId: String = PreviewQuality.HIGH.id,
    defaultSnapGuides: Boolean = true,
    defaultTimelineZoom: Float = 1f,
    defaultAudioVolume: Float = 1f,
    defaultAudioFadeMs: Long = 400L,
    defaultResolution: String = "1080p",
    defaultFps: Int = 30,
    defaultVideoCodec: String = "H264",
    defaultVideoBitrateMbps: Int = 12,
    localProjectCount: Int = 0,
    authLoading: Boolean = false,
    authError: String? = null,
    firebaseConfigWarning: String? = null,
    onToggleWatermark: (Boolean) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit = {},
    onSelectPreviewQuality: (String) -> Unit = {},
    onToggleSnapGuides: (Boolean) -> Unit = {},
    onChangeTimelineZoom: (Float) -> Unit = {},
    onChangeAudioVolume: (Float) -> Unit = {},
    onChangeAudioFadeMs: (Long) -> Unit = {},
    onChangeDefaultResolution: (String) -> Unit = {},
    onChangeDefaultFps: (Int) -> Unit = {},
    onChangeDefaultCodec: (String) -> Unit = {},
    onChangeDefaultBitrateMbps: (Int) -> Unit = {},
    onCacheCleared: (String) -> Unit = {},
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onOpenAboutCreator: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hevcSupported = remember { ExportCodecSupport.isHevcEncodingSupported() }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var projectsBytes by remember { mutableLongStateOf(0L) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            cacheBytes = StorageUtils.computeExportCacheBytes(context)
            projectsBytes = StorageUtils.computeLocalProjectsFileBytes(context)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioTopBar(
            title = "Settings",
            subtitle = "Studio preferences, storage & app info",
            onBack = onBack
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Optional Google Account / Guest Mode Card
            item {
                val visibleAuthMessage = authError ?: firebaseConfigWarning
                StudioCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isGuestMode) SkyCyan.copy(0.4f) else CharcoalOutline
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isGuestMode) "Guest Mode" else "Google Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        StatusPill(
                            label = if (isGuestMode) "OFFLINE READY" else "SYNCED",
                            accent = if (isGuestMode) SkyCyan else SuccessEmerald
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isGuestMode) {
                            "All editing tools work offline without an account. Sign in with Google optionally to sync projects to the cloud."
                        } else {
                            "Signed in with Google. Local drafts stay safe on this device even if you sign out."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (isGuestMode && !visibleAuthMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(visibleAuthMessage, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (isGuestMode) {
                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = TextPrimary, contentColor = ObsidianBlack),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_google_sign_in_button")
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(Modifier.size(18.dp), ObsidianBlack, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Connecting...")
                            } else {
                                Icon(Icons.Default.VerifiedUser, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Button(
                            onClick = onSignOut,
                            colors = ButtonDefaults.buttonColors(containerColor = ErrorRose.copy(0.16f), contentColor = ErrorRose),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // 1. General Settings
            item {
                SettingsSectionCard(title = "General", icon = Icons.Default.Settings, accent = SkyCyan) {
                    SettingsSwitchRow(
                        title = "Auto-Save Locally",
                        subtitle = "Save edits automatically when leaving the editor",
                        checked = autoSaveEnabled,
                        onCheckedChange = onToggleAutoSave,
                        testTag = "settings_autosave_switch"
                    )
                    HorizontalDivider(color = CharcoalOutlineSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Yaseen Edits Watermark",
                        subtitle = "Include creator badge on exported videos & photos",
                        checked = watermarkEnabled,
                        onCheckedChange = onToggleWatermark,
                        testTag = "settings_watermark_switch"
                    )
                    HorizontalDivider(color = CharcoalOutlineSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Touch Feedback",
                        subtitle = "Subtle haptics for snapping & key actions",
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        testTag = "settings_haptics_switch"
                    )
                }
            }

            // 2. Preview Quality (wired to InteractiveLayerCanvas bitmap decode cap)
            item {
                val activeQuality = PreviewQuality.fromId(previewQualityId)
                SettingsSectionCard(title = "Preview Quality", icon = Icons.Default.HighQuality, accent = ElectricViolet) {
                    Text(
                        "Caps overlay bitmap decode size in the live preview canvas to keep 4GB RAM devices responsive. Full resolution is always used during export.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PreviewQuality.entries) { q ->
                            FilterChip(
                                selected = activeQuality == q,
                                onClick = { onSelectPreviewQuality(q.id) },
                                label = { Text(q.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_preview_${q.id.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(activeQuality.subtitle, style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                }
            }

            // 3. Timeline Settings
            item {
                SettingsSectionCard(title = "Timeline", icon = Icons.Default.Timeline, accent = SkyCyan) {
                    SettingsSwitchRow(
                        title = "Default Magnetic Snapping",
                        subtitle = "Show alignment guides when dragging clips & layers",
                        checked = defaultSnapGuides,
                        onCheckedChange = onToggleSnapGuides,
                        testTag = "settings_snap_switch"
                    )
                    Spacer(Modifier.height(10.dp))
                    EditorSliderRow(
                        label = "Default Timeline Zoom",
                        value = defaultTimelineZoom.coerceIn(0.5f, 3f),
                        valueRange = 0.5f..3f,
                        valueLabel = "${"%.1f".format(defaultTimelineZoom)}x",
                        onValueChange = onChangeTimelineZoom,
                        accent = SkyCyan
                    )
                }
            }

            // 4. Audio Settings
            item {
                SettingsSectionCard(title = "Audio Defaults", icon = Icons.Default.GraphicEq, accent = SuccessEmerald) {
                    EditorSliderRow(
                        label = "Imported Track Volume",
                        value = defaultAudioVolume.coerceIn(0.1f, 1f),
                        valueRange = 0.1f..1f,
                        valueLabel = "${(defaultAudioVolume * 100).toInt()}%",
                        onValueChange = onChangeAudioVolume,
                        accent = SuccessEmerald
                    )
                    Spacer(Modifier.height(6.dp))
                    EditorSliderRow(
                        label = "Default Fade Duration",
                        value = defaultAudioFadeMs.toFloat().coerceIn(0f, 2000f),
                        valueRange = 0f..2000f,
                        valueLabel = "${defaultAudioFadeMs} ms",
                        onValueChange = { onChangeAudioFadeMs(it.toLong()) },
                        accent = SkyCyan
                    )
                }
            }

            // 5. Export Preferences
            item {
                SettingsSectionCard(title = "Export Preferences", icon = Icons.Default.MovieFilter, accent = ElectricViolet) {
                    Text("Default Resolution", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("720p", "1080p", "4K").forEach { res ->
                            FilterChip(
                                selected = defaultResolution == res,
                                onClick = { onChangeDefaultResolution(res) },
                                label = { Text(res) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_res_$res"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SkyCyan,
                                    selectedLabelColor = ObsidianBlack
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Default Frame Rate", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 30, 60).forEach { fps ->
                            FilterChip(
                                selected = defaultFps == fps,
                                onClick = { onChangeDefaultFps(fps) },
                                label = { Text("$fps FPS") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_fps_$fps"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet,
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Default Video Codec", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = defaultVideoCodec != "H265",
                            onClick = { onChangeDefaultCodec("H264") },
                            label = { Text("H.264 (AVC)") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_codec_h264")
                        )
                        FilterChip(
                            selected = defaultVideoCodec == "H265",
                            enabled = hevcSupported,
                            onClick = { onChangeDefaultCodec("H265") },
                            label = { Text(if (hevcSupported) "H.265 (HEVC)" else "H.265 (N/A)") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_codec_h265")
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    EditorSliderRow(
                        label = "Default Video Bitrate",
                        value = defaultVideoBitrateMbps.toFloat().coerceIn(2f, 30f),
                        valueRange = 2f..30f,
                        valueLabel = "$defaultVideoBitrateMbps Mbps",
                        onValueChange = { onChangeDefaultBitrateMbps(it.toInt()) },
                        accent = ElectricViolet
                    )
                }
            }

            // 6. Project Storage
            item {
                SettingsSectionCard(title = "Project Storage", icon = Icons.Default.Storage, accent = GoldCreator) {
                    StorageStatRow("Saved local projects", "$localProjectCount (${StorageUtils.formatBytes(projectsBytes)})")
                    Spacer(Modifier.height(6.dp))
                    StorageStatRow("Temporary export & reverse cache", StorageUtils.formatBytes(cacheBytes))
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showClearCacheDialog = true },
                        enabled = cacheBytes > 0L,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CharcoalHigh,
                            contentColor = SkyCyan,
                            disabledContainerColor = CharcoalHigh.copy(0.5f),
                            disabledContentColor = TextTertiary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (cacheBytes > 0L) "Clear Export Cache" else "Cache is Clean")
                    }
                }
            }

            // 7. App Information & Creator Credits
            item {
                StudioCard(Modifier.fillMaxWidth(), onClick = onOpenAboutCreator, borderColor = GoldCreator.copy(0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudioAsyncAsset(
                            resId = R.drawable.img_creator_logo_1798289425501,
                            contentDescription = "Yaseen Edits",
                            maxSizePx = 160,
                            modifier = Modifier.size(46.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Created by Yaseen Edits", style = MaterialTheme.typography.titleMedium, color = GoldCreator)
                            Text(
                                "Pro Editor v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Android API ${Build.VERSION.SDK_INT}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text("Tap for About Developer & brand mission", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "App & Engine Notes", icon = Icons.Default.Info, accent = TextSecondary) {
                    Text(
                        "• Local engines: Media3 ExoPlayer dual-track preview, Media3 Transformer MP4 export, OpenGL ES 2.0 effect shader, Canvas multi-layer masking, SAD motion tracking, MediaRecorder voice-over & Urdu/Arabic/English typography.\n" +
                            "• Known platform notes: Audio bitrate selector stores target metadata (Media3 encoder defaults apply on some devices). Optical video stabilization is not implemented.\n" +
                            "• Cloud services: Optional Google Sign-In, Firestore sync & community, and Gemini AI Lab require network connectivity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Clear Export Cache?", color = TextPrimary) },
            text = {
                Text(
                    "Delete ${StorageUtils.formatBytes(cacheBytes)} of temporary rendered/reversed cache files? Saved projects and presets will NOT be affected.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        scope.launch {
                            val freed = withContext(Dispatchers.IO) {
                                StorageUtils.clearExportCache(context)
                            }
                            cacheBytes = withContext(Dispatchers.IO) {
                                StorageUtils.computeExportCacheBytes(context)
                            }
                            onCacheCleared("Cleared ${StorageUtils.formatBytes(freed)} of temporary cache")
                        }
                    },
                    modifier = Modifier.testTag("confirm_clear_cache_button")
                ) { Text("Clear", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    StudioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(6.dp).size(16.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StorageStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}
