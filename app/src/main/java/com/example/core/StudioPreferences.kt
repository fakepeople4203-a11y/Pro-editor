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
}
