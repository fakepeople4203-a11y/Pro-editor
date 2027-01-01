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
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.PreviewQuality
import com.example.data.StorageUtils
import com.example.engine.ExportCodecSupport
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.YaseenEditXCreatorMark
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SuccessEmerald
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
    onBack: () -> Unit,
    appearance: AppearancePreferences = AppearancePreferences(),
    onApplyTheme: (String) -> Unit = {},
    onSelectBuiltInWallpaper: (String) -> Unit = {},
    onImportWallpaperUri: (android.net.Uri) -> Unit = {},
    onUpdateWallpaperAdjustments: (opacity: Float?, blurDp: Float?, brightness: Float?, darkOverlay: Float?) -> Unit = { _, _, _, _ -> },
    onRemoveCustomWallpaper: () -> Unit = {},
    onResetWallpaper: () -> Unit = {},
    onSaveAppearance: (AppearancePreferences) -> Unit = {},
    onResetAllAppearanceDefaults: () -> Unit = {},
    userDisplayName: String? = null,
    userEmail: String? = null,
    userPhotoUrl: String? = null,
    userEmailVerified: Boolean = false,
    appLanguage: String = "en",
    privacyLocalOnly: Boolean = false,
    crashRecoveryEnabled: Boolean = true,
    notifyExports: Boolean = true,
    notifyAutoSave: Boolean = true,
    notifyCommunity: Boolean = false,
    onChangeAppLanguage: (String) -> Unit = {},
    onTogglePrivacyLocalOnly: (Boolean) -> Unit = {},
    onToggleCrashRecovery: (Boolean) -> Unit = {},
    onToggleNotifyExports: (Boolean) -> Unit = {},
    onToggleNotifyAutoSave: (Boolean) -> Unit = {},
    onToggleNotifyCommunity: (Boolean) -> Unit = {},
    onOpenEmojiStudio: () -> Unit = {},
    defaultEmojiStyle: String = "ANDROID",
    onChangeEmojiStyle: (String) -> Unit = {},
    doctorAutoScan: Boolean = true,
    doctorAllowAutoFix: Boolean = true,
    doctorReportCount: Int = 0,
    styleAutoExtractGrade: Boolean = true,
    styleProfileCount: Int = 0,
    defaultEmotionCategory: String = "CINEMATIC",
    emotionAutoAnalyze: Boolean = true,
    emotionBeatSync: Boolean = true,
    emotionAnimationIntensity: Float = 1f,
    emotionApplyGrade: Boolean = true,
    onToggleDoctorAutoScan: (Boolean) -> Unit = {},
    onToggleDoctorAllowAutoFix: (Boolean) -> Unit = {},
    onClearDoctorHistory: () -> Unit = {},
    onToggleStyleAutoExtractGrade: (Boolean) -> Unit = {},
    onChangeDefaultEmotionCategory: (String) -> Unit = {},
    onToggleEmotionAutoAnalyze: (Boolean) -> Unit = {},
    onToggleEmotionBeatSync: (Boolean) -> Unit = {},
    onChangeEmotionIntensity: (Float) -> Unit = {},
    onToggleEmotionApplyGrade: (Boolean) -> Unit = {},
    onOpenEditDoctor: () -> Unit = {},
    onOpenStyleDna: () -> Unit = {},
    onOpenEmotionSync: () -> Unit = {},
    onOpenTimeMachine: () -> Unit = {},
    onOpenMultiVersion: () -> Unit = {}
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hevcSupported = remember { ExportCodecSupport.isHevcEncodingSupported() }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var projectsBytes by remember { mutableLongStateOf(0L) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            cacheBytes = StorageUtils.computeExportCacheBytes(context)
            projectsBytes = StorageUtils.computeLocalProjectsFileBytes(context)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(
            title = "Settings",
            subtitle = "Theme studio, wallpapers & preferences",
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
                    borderColor = palette.border
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isGuestMode) "Guest Mode" else "Google Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        StatusPill(
                            label = if (isGuestMode) "OFFLINE READY" else "SYNCED",
                            accent = if (isGuestMode) palette.secondary else SuccessEmerald
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (!isGuestMode && (!userDisplayName.isNullOrBlank() || !userEmail.isNullOrBlank())) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            if (!userPhotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = userPhotoUrl,
                                    contentDescription = "Google account profile picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(42.dp).clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = palette.primary.copy(alpha = 0.25f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            (userDisplayName ?: userEmail ?: "G").take(1).uppercase(),
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        userDisplayName?.ifBlank { "Google Creator" } ?: "Google Creator",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary
                                    )
                                    if (userEmailVerified) {
                                        Icon(
                                            Icons.Default.Verified,
                                            contentDescription = "Verified Google account",
                                            tint = palette.secondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                if (!userEmail.isNullOrBlank()) {
                                    Text(userEmail, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                            }
                        }
                    } else {
                        Text(
                            if (isGuestMode) {
                                "All editing tools work offline without an account. Continue with Google optionally to sync projects and unlock cloud tools."
                            } else {
                                "Signed in with Google. Local drafts stay safe on this device even if you sign out."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    if (isGuestMode && !visibleAuthMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(visibleAuthMessage, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (isGuestMode) {
                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.textPrimary, contentColor = palette.secondaryBackground),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_google_sign_in_button")
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(Modifier.size(18.dp), palette.secondaryBackground, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Connecting...")
                            } else {
                                Icon(Icons.Default.VerifiedUser, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Button(
                            onClick = { showSignOutConfirmDialog = true },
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
                SettingsSectionCard(title = "General", icon = Icons.Default.Settings, accent = palette.secondary) {
                    SettingsSwitchRow(
                        title = "Auto-Save Locally",
                        subtitle = "Save edits automatically when leaving the editor",
                        checked = autoSaveEnabled,
                        onCheckedChange = onToggleAutoSave,
                        testTag = "settings_autosave_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Yaseen EditX Watermark",
                        subtitle = "Include creator badge on exported videos & photos",
                        checked = watermarkEnabled,
                        onCheckedChange = onToggleWatermark,
                        testTag = "settings_watermark_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Touch Feedback",
                        subtitle = "Subtle haptics for snapping & key actions",
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        testTag = "settings_haptics_switch"
                    )
                }
            }

            // 1B. Theme Studio, Custom Wallpaper System & Advanced Appearance Controls
            item {
                ThemeAndWallpaperStudioSection(
                    appearance = appearance,
                    onApplyTheme = onApplyTheme,
                    onSelectBuiltInWallpaper = onSelectBuiltInWallpaper,
                    onImportWallpaperUri = onImportWallpaperUri,
                    onUpdateWallpaperAdjustments = onUpdateWallpaperAdjustments,
                    onRemoveCustomWallpaper = onRemoveCustomWallpaper,
                    onResetWallpaper = onResetWallpaper,
                    onSaveAppearance = onSaveAppearance,
                    onResetAllDefaults = onResetAllAppearanceDefaults,
                    initiallyExpanded = true
                )
            }

            // 1C. Language
            item {
                val langOptions = listOf("en" to "English", "ur" to "اردو (Urdu)", "ar" to "العربية (Arabic)")
                SettingsSectionCard(title = "Language", icon = Icons.Default.Language, accent = palette.secondary) {
                    Text(
                        "Preferred studio script & caption default. Full RTL shaping is built in for Urdu & Arabic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(langOptions) { (code, label) ->
                            FilterChip(
                                selected = appLanguage == code,
                                onClick = { onChangeAppLanguage(code) },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_lang_$code"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 12.dp))
                    Text(
                        "Default Emoji Style",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Choose native Android Unicode emojis or our original glossy iOS-inspired pack. Both remain available in Text Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    EmojiStyleSelectorBar(
                        selectedMode = com.example.data.EmojiStyleMode.fromId(defaultEmojiStyle),
                        onSelectMode = { mode -> onChangeEmojiStyle(mode.id) }
                    )
                }
            }

            // 1D. Privacy & Security
            item {
                SettingsSectionCard(title = "Privacy & Security", icon = Icons.Default.Security, accent = SuccessEmerald) {
                    SettingsSwitchRow(
                        title = "Local-Only Mode",
                        subtitle = "Keep project editing offline and avoid automatic cloud sync",
                        checked = privacyLocalOnly,
                        onCheckedChange = onTogglePrivacyLocalOnly,
                        testTag = "settings_privacy_local_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Crash Recovery Snapshots",
                        subtitle = "Maintain a recoverable local draft snapshot while editing",
                        checked = crashRecoveryEnabled,
                        onCheckedChange = onToggleCrashRecovery,
                        testTag = "settings_crash_recovery_switch"
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Media files, custom emojis, and fonts remain inside private app storage unless exported by you.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary
                    )
                }
            }

            // 1E. Notifications
            item {
                SettingsSectionCard(title = "Notifications", icon = Icons.Default.Notifications, accent = palette.gold) {
                    SettingsSwitchRow(
                        title = "Export Complete Alerts",
                        subtitle = "Show confirmation banner when HD MP4/PNG rendering finishes",
                        checked = notifyExports,
                        onCheckedChange = onToggleNotifyExports,
                        testTag = "settings_notify_exports_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Auto-Save Reminders",
                        subtitle = "Confirm when drafts are saved safely to device storage",
                        checked = notifyAutoSave,
                        onCheckedChange = onToggleNotifyAutoSave,
                        testTag = "settings_notify_autosave_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Community Alerts",
                        subtitle = "Surface replies and likes when signed in with Google",
                        checked = notifyCommunity,
                        onCheckedChange = onToggleNotifyCommunity,
                        testTag = "settings_notify_community_switch"
                    )
                }
            }

            // 2. Preview Quality (wired to InteractiveLayerCanvas bitmap decode cap)
            item {
                val activeQuality = PreviewQuality.fromId(previewQualityId)
                SettingsSectionCard(title = "Preview Quality", icon = Icons.Default.HighQuality, accent = palette.primary) {
                    Text(
                        "Caps overlay bitmap decode size in the live preview canvas to keep 4GB RAM devices responsive. Full resolution is always used during export.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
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
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(activeQuality.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                }
            }

            // 3. Timeline Settings
            item {
                SettingsSectionCard(title = "Timeline", icon = Icons.Default.Timeline, accent = palette.secondary) {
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
                        accent = palette.secondary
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
                        accent = palette.secondary
                    )
                }
            }

            // 5. Export Preferences
            item {
                SettingsSectionCard(title = "Export Preferences", icon = Icons.Default.MovieFilter, accent = palette.primary) {
                    Text("Default Resolution", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("720p", "1080p", "4K").forEach { res ->
                            FilterChip(
                                selected = defaultResolution == res,
                                onClick = { onChangeDefaultResolution(res) },
                                label = { Text(res) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_res_$res"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.secondary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Default Frame Rate", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 30, 60).forEach { fps ->
                            FilterChip(
                                selected = defaultFps == fps,
                                onClick = { onChangeDefaultFps(fps) },
                                label = { Text("$fps FPS") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_fps_$fps"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Default Video Codec", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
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
                        accent = palette.primary
                    )
                }
            }

            // 6. Project Storage
            item {
                SettingsSectionCard(title = "Project Storage", icon = Icons.Default.Storage, accent = palette.gold) {
                    StorageStatRow("Saved local projects", "$localProjectCount (${StorageUtils.formatBytes(projectsBytes)})")
                    Spacer(Modifier.height(6.dp))
                    StorageStatRow("Temporary export & reverse cache", StorageUtils.formatBytes(cacheBytes))
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showClearCacheDialog = true },
                        enabled = cacheBytes > 0L,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.cardHigh,
                            contentColor = palette.secondary,
                            disabledContainerColor = palette.cardHigh.copy(0.5f),
                            disabledContentColor = palette.textTertiary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (cacheBytes > 0L) "Clear Export Cache" else "Cache is Clean")
                    }
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = onOpenEmojiStudio,
                        border = BorderStroke(1.dp, palette.primary.copy(0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_open_emoji_studio_button")
                    ) {
                        Icon(Icons.Default.SentimentSatisfiedAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Manage Custom Emoji Studio")
                    }
                }
            }

            // 6B. Timeline Time Machine & Multi-Version Studio Shortcuts
            item {
                SettingsSectionCard(title = "History & Versions", icon = Icons.Default.Timeline, accent = palette.secondary) {
                    Text(
                        "Inspect editing history snapshots or create independent project versions without losing original media.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenTimeMachine,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_open_time_machine_button")
                        ) { Text("Time Machine") }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onOpenMultiVersion,
                            border = BorderStroke(1.dp, palette.secondary.copy(0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.secondary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_open_versions_button")
                        ) { Text("Versions") }
                    }
                }
            }

            // 7. App Information & Creator Credits
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = palette.gold.copy(alpha = 0.42f),
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenAboutCreator
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        YaseenEditXCreatorMark(size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Created by Yaseen EditX", style = MaterialTheme.typography.titleMedium, color = palette.gold)
                            Text(
                                "Pro Editor v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Android API ${Build.VERSION.SDK_INT}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Text("Tap for About Developer & brand mission", style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "AI Edit Doctor Settings", icon = Icons.Default.VerifiedUser, accent = SuccessEmerald) {
                    SettingsSwitchRow(
                        title = "Auto-Scan on Open",
                        subtitle = "Run project diagnostics automatically when opening AI Edit Doctor",
                        checked = doctorAutoScan,
                        onCheckedChange = onToggleDoctorAutoScan,
                        testTag = "settings_doctor_autoscan_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Allow Safe Automatic Fixes",
                        subtitle = "Show one-tap undoable fixes for text, timing & export issues",
                        checked = doctorAllowAutoFix,
                        onCheckedChange = onToggleDoctorAllowAutoFix,
                        testTag = "settings_doctor_autofix_switch"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenEditDoctor,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Open Doctor") }
                        TextButton(
                            onClick = onClearDoctorHistory,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Clear History ($doctorReportCount)", color = palette.secondary) }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "Style DNA Settings", icon = Icons.Default.MovieFilter, accent = palette.primary) {
                    SettingsSwitchRow(
                        title = "Auto-Extract Color Grade",
                        subtitle = "Include brightness, contrast & warmth when analyzing reference videos",
                        checked = styleAutoExtractGrade,
                        onCheckedChange = onToggleStyleAutoExtractGrade,
                        testTag = "settings_style_extract_grade_switch"
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$styleProfileCount saved Style DNA profile${if (styleProfileCount == 1) "" else "s"} stored locally.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onOpenStyleDna,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Manage Style DNA Profiles") }
                }
            }

            item {
                SettingsSectionCard(title = "Emotion Sync Settings", icon = Icons.Default.GraphicEq, accent = palette.secondary) {
                    Text("Default Emotion Category", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(com.example.engine.EmotionCategory.entries) { cat ->
                            FilterChip(
                                selected = defaultEmotionCategory.equals(cat.id, ignoreCase = true),
                                onClick = { onChangeDefaultEmotionCategory(cat.id) },
                                label = { Text(cat.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_emotion_${cat.id.lowercase()}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingsSwitchRow(
                        title = "Auto-Analyze Existing Text",
                        subtitle = "Detect tone automatically when opening Emotion Sync Studio",
                        checked = emotionAutoAnalyze,
                        onCheckedChange = onToggleEmotionAutoAnalyze,
                        testTag = "settings_emotion_auto_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Snap Captions to Audio Beats",
                        subtitle = "Align caption timing to measured beat peaks when audio is present",
                        checked = emotionBeatSync,
                        onCheckedChange = onToggleEmotionBeatSync,
                        testTag = "settings_emotion_beatsync_switch"
                    )
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Apply Mood Grade Suggestions",
                        subtitle = "Default toggle for pairing color mood with caption sync",
                        checked = emotionApplyGrade,
                        onCheckedChange = onToggleEmotionApplyGrade,
                        testTag = "settings_emotion_grade_switch"
                    )
                    Spacer(Modifier.height(8.dp))
                    EditorSliderRow(
                        label = "Animation Intensity",
                        value = emotionAnimationIntensity.coerceIn(0.4f, 1.4f),
                        valueRange = 0.4f..1.4f,
                        valueLabel = "${(emotionAnimationIntensity * 100).toInt()}%",
                        onValueChange = onChangeEmotionIntensity,
                        accent = palette.secondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onOpenEmotionSync,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.secondary, contentColor = palette.secondaryBackground),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Open Emotion Sync Studio") }
                }
            }

            item {
                SettingsSectionCard(title = "App & Engine Notes", icon = Icons.Default.Info, accent = palette.textSecondary) {
                    Text(
                        "• Local engines: Media3 ExoPlayer dual-track preview, Media3 Transformer MP4 export, OpenGL ES 2.0 effect shader, Canvas multi-layer masking, SAD motion tracking, MediaRecorder voice-over & Urdu/Arabic/English typography.\n" +
                            "• Signature studios: AI Edit Doctor, Style DNA Studio & Emotion Sync Engine run fully on-device with persistent local JSON storage.\n" +
                            "• Known platform notes: Audio bitrate selector stores target metadata (Media3 encoder defaults apply on some devices). Optical video stabilization is not implemented.\n" +
                            "• Cloud services: Optional Google Sign-In, Firestore sync & community, and Gemini AI Lab require network connectivity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Clear Export Cache?", color = palette.textPrimary) },
            text = {
                Text(
                    "Delete ${StorageUtils.formatBytes(cacheBytes)} of temporary rendered/reversed cache files? Saved projects and presets will NOT be affected.",
                    color = palette.textSecondary,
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
                ) { Text("Clear", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Sign out of Google?", color = palette.textPrimary) },
            text = {
                Text(
                    "Your local projects, custom emojis, fonts, and themes stay safe on this device. You can continue with Google again anytime.",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirmDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("settings_confirm_sign_out_button")
                ) { Text("Sign Out", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
            modifier = Modifier.testTag("settings_sign_out_confirm_dialog")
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
    val palette = LocalStudioPalette.current
    StudioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            com.example.ui.components.StudioIconBadge(
                icon = icon,
                accent = accent,
                contentDescription = null,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 10.dp
            )
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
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
    val palette = LocalStudioPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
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
    val palette = LocalStudioPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
    }
}
