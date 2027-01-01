package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "pro_editor_prefs")

enum class PreviewQuality(val id: String, val label: String, val maxDecodePx: Int, val subtitle: String) {
    LOW("LOW", "Draft 360p", 360, "Fastest on 4GB RAM devices"),
    MEDIUM("MEDIUM", "Balanced 540p", 540, "Smooth editing & sharp overlays"),
    HIGH("HIGH", "Sharp 720p", 720, "Highest preview detail");

    companion object {
        fun fromId(id: String?): PreviewQuality =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HIGH
    }
}

class StudioPreferences(private val context: Context) {
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_done")
    private val watermarkEnabledKey = booleanPreferencesKey("creator_watermark_enabled")
    private val defaultResolutionKey = stringPreferencesKey("default_resolution")
    private val defaultFpsKey = intPreferencesKey("default_fps")
    private val autoSaveKey = booleanPreferencesKey("auto_save_enabled")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")

    // Phase 7 studio preferences wired to real editor behavior
    private val previewQualityKey = stringPreferencesKey("preview_quality")
    private val defaultSnapGuidesKey = booleanPreferencesKey("default_snap_guides")
    private val defaultTimelineZoomKey = floatPreferencesKey("default_timeline_zoom")
    private val defaultVideoCodecKey = stringPreferencesKey("default_video_codec")
    private val defaultVideoBitrateMbpsKey = intPreferencesKey("default_video_bitrate_mbps")
    private val defaultAudioVolumeKey = floatPreferencesKey("default_audio_volume")
    private val defaultAudioFadeMsKey = longPreferencesKey("default_audio_fade_ms")

    // Final Production Completion settings (Language, Privacy & Security, Notifications)
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val privacyLocalOnlyKey = booleanPreferencesKey("privacy_local_only")
    private val crashRecoveryEnabledKey = booleanPreferencesKey("crash_recovery_enabled")
    private val notifyExportsKey = booleanPreferencesKey("notify_exports")
    private val notifyAutoSaveKey = booleanPreferencesKey("notify_auto_save")
    private val notifyCommunityKey = booleanPreferencesKey("notify_community")
    private val emojiStyleModeKey = stringPreferencesKey("emoji_style_mode")

    // Signature features settings (AI Edit Doctor, Style DNA, Emotion Sync)
    private val doctorAutoScanKey = booleanPreferencesKey("doctor_auto_scan")
    private val doctorAllowAutoFixKey = booleanPreferencesKey("doctor_allow_auto_fix")
    private val doctorEnabledCategoriesKey = stringPreferencesKey("doctor_enabled_categories")
    private val defaultStyleDnaIdKey = stringPreferencesKey("default_style_dna_id")
    private val styleAutoExtractGradeKey = booleanPreferencesKey("style_auto_extract_grade")
    private val defaultEmotionCategoryKey = stringPreferencesKey("default_emotion_category")
    private val emotionAutoAnalyzeKey = booleanPreferencesKey("emotion_auto_analyze")
    private val emotionBeatSyncKey = booleanPreferencesKey("emotion_beat_sync")
    private val emotionAnimationIntensityKey = floatPreferencesKey("emotion_animation_intensity")
    private val emotionApplyGradeKey = booleanPreferencesKey("emotion_apply_grade")

    val onboardingCompleted: Flow<Boolean> = context.studioDataStore.data.map {
        it[onboardingDoneKey] ?: false
    }

    val watermarkEnabled: Flow<Boolean> = context.studioDataStore.data.map {
        it[watermarkEnabledKey] ?: true
    }

    val defaultResolution: Flow<String> = context.studioDataStore.data.map {
        it[defaultResolutionKey] ?: "1080p"
    }

    val defaultFps: Flow<Int> = context.studioDataStore.data.map {
        it[defaultFpsKey] ?: 30
    }

    val autoSaveEnabled: Flow<Boolean> = context.studioDataStore.data.map {
        it[autoSaveKey] ?: true
    }

    val hapticsEnabled: Flow<Boolean> = context.studioDataStore.data.map {
        it[hapticsKey] ?: true
    }

    val previewQuality: Flow<String> = context.studioDataStore.data.map {
        it[previewQualityKey] ?: PreviewQuality.HIGH.id
    }

    val defaultSnapGuides: Flow<Boolean> = context.studioDataStore.data.map {
        it[defaultSnapGuidesKey] ?: true
    }

    val defaultTimelineZoom: Flow<Float> = context.studioDataStore.data.map {
        (it[defaultTimelineZoomKey] ?: 1f).coerceIn(0.5f, 3f)
    }

    val defaultVideoCodec: Flow<String> = context.studioDataStore.data.map {
        it[defaultVideoCodecKey] ?: "H264"
    }

    val defaultVideoBitrateMbps: Flow<Int> = context.studioDataStore.data.map {
        (it[defaultVideoBitrateMbpsKey] ?: 12).coerceIn(2, 30)
    }

    val defaultAudioVolume: Flow<Float> = context.studioDataStore.data.map {
        (it[defaultAudioVolumeKey] ?: 1f).coerceIn(0.1f, 1f)
    }

    val defaultAudioFadeMs: Flow<Long> = context.studioDataStore.data.map {
        (it[defaultAudioFadeMsKey] ?: 400L).coerceIn(0L, 2000L)
    }

    val appLanguage: Flow<String> = context.studioDataStore.data.map {
        it[appLanguageKey] ?: "en"
    }

    val privacyLocalOnly: Flow<Boolean> = context.studioDataStore.data.map {
        it[privacyLocalOnlyKey] ?: false
    }

    val crashRecoveryEnabled: Flow<Boolean> = context.studioDataStore.data.map {
        it[crashRecoveryEnabledKey] ?: true
    }

    val notifyExports: Flow<Boolean> = context.studioDataStore.data.map {
        it[notifyExportsKey] ?: true
    }

    val notifyAutoSave: Flow<Boolean> = context.studioDataStore.data.map {
        it[notifyAutoSaveKey] ?: true
    }

    val notifyCommunity: Flow<Boolean> = context.studioDataStore.data.map {
        it[notifyCommunityKey] ?: false
    }

    val emojiStyleMode: Flow<String> = context.studioDataStore.data.map {
        it[emojiStyleModeKey] ?: "ANDROID"
    }

    val doctorAutoScan: Flow<Boolean> = context.studioDataStore.data.map {
        it[doctorAutoScanKey] ?: true
    }

    val doctorAllowAutoFix: Flow<Boolean> = context.studioDataStore.data.map {
        it[doctorAllowAutoFixKey] ?: true
    }

    val doctorEnabledCategoriesCsv: Flow<String> = context.studioDataStore.data.map {
        it[doctorEnabledCategoriesKey] ?: "TEXT,MEDIA,AUDIO,TIMELINE,EXPORT,FONTS,COMPATIBILITY"
    }

    val defaultStyleDnaId: Flow<String> = context.studioDataStore.data.map {
        it[defaultStyleDnaIdKey] ?: "dna_midnight_cinema"
    }

    val styleAutoExtractGrade: Flow<Boolean> = context.studioDataStore.data.map {
        it[styleAutoExtractGradeKey] ?: true
    }

    val defaultEmotionCategory: Flow<String> = context.studioDataStore.data.map {
        it[defaultEmotionCategoryKey] ?: "CINEMATIC"
    }

    val emotionAutoAnalyze: Flow<Boolean> = context.studioDataStore.data.map {
        it[emotionAutoAnalyzeKey] ?: true
    }

    val emotionBeatSync: Flow<Boolean> = context.studioDataStore.data.map {
        it[emotionBeatSyncKey] ?: true
    }

    val emotionAnimationIntensity: Flow<Float> = context.studioDataStore.data.map {
        (it[emotionAnimationIntensityKey] ?: 1f).coerceIn(0.4f, 1.4f)
    }

    val emotionApplyGrade: Flow<Boolean> = context.studioDataStore.data.map {
        it[emotionApplyGradeKey] ?: true
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.studioDataStore.edit { it[onboardingDoneKey] = done }
    }

    suspend fun setWatermarkEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[watermarkEnabledKey] = enabled }
    }

    suspend fun setDefaultResolution(resolution: String) {
        context.studioDataStore.edit { it[defaultResolutionKey] = resolution }
    }

    suspend fun setDefaultFps(fps: Int) {
        context.studioDataStore.edit { it[defaultFpsKey] = fps }
    }

    suspend fun setAutoSaveEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[autoSaveKey] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[hapticsKey] = enabled }
    }

    suspend fun setPreviewQuality(qualityId: String) {
        val resolved = PreviewQuality.fromId(qualityId).id
        context.studioDataStore.edit { it[previewQualityKey] = resolved }
    }

    suspend fun setDefaultSnapGuides(enabled: Boolean) {
        context.studioDataStore.edit { it[defaultSnapGuidesKey] = enabled }
    }

    suspend fun setDefaultTimelineZoom(zoom: Float) {
        context.studioDataStore.edit { it[defaultTimelineZoomKey] = zoom.coerceIn(0.5f, 3f) }
    }

    suspend fun setDefaultVideoCodec(codec: String) {
        val resolved = if (codec == "H265") "H265" else "H264"
        context.studioDataStore.edit { it[defaultVideoCodecKey] = resolved }
    }

    suspend fun setDefaultVideoBitrateMbps(mbps: Int) {
        context.studioDataStore.edit { it[defaultVideoBitrateMbpsKey] = mbps.coerceIn(2, 30) }
    }

    suspend fun setDefaultAudioVolume(volume: Float) {
        context.studioDataStore.edit { it[defaultAudioVolumeKey] = volume.coerceIn(0.1f, 1f) }
    }

    suspend fun setDefaultAudioFadeMs(fadeMs: Long) {
        context.studioDataStore.edit { it[defaultAudioFadeMsKey] = fadeMs.coerceIn(0L, 2000L) }
    }

    suspend fun setAppLanguage(langCode: String) {
        val clean = when (langCode.lowercase()) {
            "ur" -> "ur"
            "ar" -> "ar"
            else -> "en"
        }
        context.studioDataStore.edit { it[appLanguageKey] = clean }
    }

    suspend fun setPrivacyLocalOnly(enabled: Boolean) {
        context.studioDataStore.edit { it[privacyLocalOnlyKey] = enabled }
    }

    suspend fun setCrashRecoveryEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[crashRecoveryEnabledKey] = enabled }
    }

    suspend fun setNotifyExports(enabled: Boolean) {
        context.studioDataStore.edit { it[notifyExportsKey] = enabled }
    }

    suspend fun setNotifyAutoSave(enabled: Boolean) {
        context.studioDataStore.edit { it[notifyAutoSaveKey] = enabled }
    }

    suspend fun setNotifyCommunity(enabled: Boolean) {
        context.studioDataStore.edit { it[notifyCommunityKey] = enabled }
    }

    suspend fun setEmojiStyleMode(modeId: String) {
        val clean = if (modeId.equals("IOS_INSPIRED", ignoreCase = true)) "IOS_INSPIRED" else "ANDROID"
        context.studioDataStore.edit { it[emojiStyleModeKey] = clean }
    }

    suspend fun setDoctorAutoScan(enabled: Boolean) {
        context.studioDataStore.edit { it[doctorAutoScanKey] = enabled }
    }

    suspend fun setDoctorAllowAutoFix(enabled: Boolean) {
        context.studioDataStore.edit { it[doctorAllowAutoFixKey] = enabled }
    }

    suspend fun setDoctorEnabledCategoriesCsv(csv: String) {
        context.studioDataStore.edit { it[doctorEnabledCategoriesKey] = csv }
    }

    suspend fun setDefaultStyleDnaId(id: String) {
        context.studioDataStore.edit { it[defaultStyleDnaIdKey] = id }
    }

    suspend fun setStyleAutoExtractGrade(enabled: Boolean) {
        context.studioDataStore.edit { it[styleAutoExtractGradeKey] = enabled }
    }

    suspend fun setDefaultEmotionCategory(id: String) {
        context.studioDataStore.edit { it[defaultEmotionCategoryKey] = id }
    }

    suspend fun setEmotionAutoAnalyze(enabled: Boolean) {
        context.studioDataStore.edit { it[emotionAutoAnalyzeKey] = enabled }
    }

    suspend fun setEmotionBeatSync(enabled: Boolean) {
        context.studioDataStore.edit { it[emotionBeatSyncKey] = enabled }
    }

    suspend fun setEmotionAnimationIntensity(value: Float) {
        context.studioDataStore.edit { it[emotionAnimationIntensityKey] = value.coerceIn(0.4f, 1.4f) }
    }

    suspend fun setEmotionApplyGrade(enabled: Boolean) {
        context.studioDataStore.edit { it[emotionApplyGradeKey] = enabled }
    }
}
