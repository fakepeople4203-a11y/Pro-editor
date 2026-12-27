package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "pro_editor_prefs")

class StudioPreferences(private val context: Context) {
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_done")
    private val watermarkEnabledKey = booleanPreferencesKey("creator_watermark_enabled")
    private val defaultResolutionKey = stringPreferencesKey("default_resolution")
    private val defaultFpsKey = intPreferencesKey("default_fps")
    private val autoSaveKey = booleanPreferencesKey("auto_save_enabled")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")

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
}
