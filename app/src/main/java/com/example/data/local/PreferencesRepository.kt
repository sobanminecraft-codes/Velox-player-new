package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ResumeBehavior
import com.example.data.model.SortOption
import com.example.data.model.SubtitleBgOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.UserPreferences
import com.example.data.model.ViewMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.veloxDataStore: DataStore<Preferences> by preferencesDataStore(name = "velox_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DOUBLE_TAP_SEEK = intPreferencesKey("double_tap_seek")
        val RESUME_BEHAVIOR = stringPreferencesKey("resume_behavior")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val PIP_ON_LEAVE = booleanPreferencesKey("pip_on_leave")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SUBTITLE_SIZE = stringPreferencesKey("subtitle_size")
        val SUBTITLE_BG = stringPreferencesKey("subtitle_bg")
    }

    val preferencesFlow: Flow<UserPreferences> = context.veloxDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            viewMode = prefs[Keys.VIEW_MODE]?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() } ?: ViewMode.LIST,
            sortOption = prefs[Keys.SORT_OPTION]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() } ?: SortOption.DATE_ADDED_DESC,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK] ?: 10,
            resumeBehavior = prefs[Keys.RESUME_BEHAVIOR]?.let { runCatching { ResumeBehavior.valueOf(it) }.getOrNull() } ?: ResumeBehavior.ASK,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            pipOnLeave = prefs[Keys.PIP_ON_LEAVE] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            subtitleSize = prefs[Keys.SUBTITLE_SIZE]?.let { runCatching { SubtitleSizeOption.valueOf(it) }.getOrNull() } ?: SubtitleSizeOption.MEDIUM,
            subtitleBg = prefs[Keys.SUBTITLE_BG]?.let { runCatching { SubtitleBgOption.valueOf(it) }.getOrNull() } ?: SubtitleBgOption.TRANSLUCENT,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setViewMode(mode: ViewMode) = edit { it[Keys.VIEW_MODE] = mode.name }
    suspend fun setSortOption(option: SortOption) = edit { it[Keys.SORT_OPTION] = option.name }
    suspend fun setDefaultSpeed(speed: Float) = edit { it[Keys.DEFAULT_SPEED] = speed }
    suspend fun setDoubleTapSeekSeconds(seconds: Int) = edit { it[Keys.DOUBLE_TAP_SEEK] = seconds }
    suspend fun setResumeBehavior(behavior: ResumeBehavior) = edit { it[Keys.RESUME_BEHAVIOR] = behavior.name }
    suspend fun setAutoPlayNext(enabled: Boolean) = edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    suspend fun setPipOnLeave(enabled: Boolean) = edit { it[Keys.PIP_ON_LEAVE] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    suspend fun setSubtitleSize(size: SubtitleSizeOption) = edit { it[Keys.SUBTITLE_SIZE] = size.name }
    suspend fun setSubtitleBg(bg: SubtitleBgOption) = edit { it[Keys.SUBTITLE_BG] = bg.name }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.veloxDataStore.edit { block(it) }
    }
}
