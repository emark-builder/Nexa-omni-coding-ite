package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.MotionPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexa_studio_settings")

enum class PreviewViewport(val label: String, val widthDp: Int?) {
    MOBILE("Mobile", 390),
    TABLET("Tablet", 768),
    DESKTOP("Desktop", null)
}

data class StudioSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val motionPreference: MotionPreference = MotionPreference.SYSTEM,
    val editorFontSizeSp: Int = 14,
    val tabSize: Int = 2,
    val wordWrap: Boolean = false,
    val showLineNumbers: Boolean = true,
    val autoIndent: Boolean = true,
    val autoSave: Boolean = true,
    val defaultViewport: PreviewViewport = PreviewViewport.MOBILE,
    val previewJavaScriptEnabled: Boolean = true,
    val previewAutoOpenConsoleOnError: Boolean = true,
    val executionApiUrl: String = "https://emkc.org/api/v2/piston/execute",
    val apkBuildServerUrl: String = "",
    val defaultPackagePrefix: String = "com.developer.",
    val lastProjectsSearch: String = "",
    val lastProjectsFilterLangId: String? = null,
    val lastEditorTabName: String = "CODE",
    val explorerPinnedOpen: Boolean = true,
    val recentCommandIds: List<String> = emptyList(),
    val hasSeenIntro: Boolean = false
)

class SettingsStore(private val context: Context) {
    private val dataStore = context.applicationContext.nexaDataStore

    val settingsFlow: Flow<StudioSettings> = dataStore.data.map { prefs ->
        StudioSettings(
            themeMode = runCatching {
                AppThemeMode.valueOf(prefs[KEY_THEME] ?: AppThemeMode.DARK.name)
            }.getOrDefault(AppThemeMode.DARK),
            motionPreference = runCatching {
                MotionPreference.valueOf(prefs[KEY_MOTION] ?: MotionPreference.SYSTEM.name)
            }.getOrDefault(MotionPreference.SYSTEM),
            editorFontSizeSp = (prefs[KEY_FONT_SIZE] ?: 14).coerceIn(10, 24),
            tabSize = (prefs[KEY_TAB_SIZE] ?: 2).coerceIn(2, 8),
            wordWrap = prefs[KEY_WORD_WRAP] ?: false,
            showLineNumbers = prefs[KEY_LINE_NUMBERS] ?: true,
            autoIndent = prefs[KEY_AUTO_INDENT] ?: true,
            autoSave = prefs[KEY_AUTO_SAVE] ?: true,
            defaultViewport = runCatching {
                PreviewViewport.valueOf(prefs[KEY_VIEWPORT] ?: PreviewViewport.MOBILE.name)
            }.getOrDefault(PreviewViewport.MOBILE),
            previewJavaScriptEnabled = prefs[KEY_PREVIEW_JS] ?: true,
            previewAutoOpenConsoleOnError = prefs[KEY_CONSOLE_AUTO] ?: true,
            executionApiUrl = prefs[KEY_EXECUTION_URL] ?: "https://emkc.org/api/v2/piston/execute",
            apkBuildServerUrl = prefs[KEY_APK_SERVER_URL] ?: "",
            defaultPackagePrefix = prefs[KEY_PKG_PREFIX] ?: "com.developer.",
            lastProjectsSearch = prefs[KEY_PROJECTS_SEARCH] ?: "",
            lastProjectsFilterLangId = prefs[KEY_PROJECTS_FILTER_LANG]?.takeIf { it.isNotBlank() },
            lastEditorTabName = prefs[KEY_LAST_EDITOR_TAB] ?: "CODE",
            explorerPinnedOpen = prefs[KEY_EXPLORER_PINNED] ?: true,
            recentCommandIds = (prefs[KEY_RECENT_COMMANDS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(8),
            hasSeenIntro = prefs[KEY_HAS_SEEN_INTRO] ?: false
        )
    }

    suspend fun updateTheme(mode: AppThemeMode) {
        dataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun updateMotionPreference(pref: MotionPreference) {
        dataStore.edit { it[KEY_MOTION] = pref.name }
    }

    suspend fun updateFontSize(sizeSp: Int) {
        dataStore.edit { it[KEY_FONT_SIZE] = sizeSp.coerceIn(10, 24) }
    }

    suspend fun updateTabSize(spaces: Int) {
        dataStore.edit { it[KEY_TAB_SIZE] = spaces.coerceIn(2, 8) }
    }

    suspend fun updateWordWrap(enabled: Boolean) {
        dataStore.edit { it[KEY_WORD_WRAP] = enabled }
    }

    suspend fun updateShowLineNumbers(enabled: Boolean) {
        dataStore.edit { it[KEY_LINE_NUMBERS] = enabled }
    }

    suspend fun updateAutoIndent(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_INDENT] = enabled }
    }

    suspend fun updateAutoSave(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_SAVE] = enabled }
    }

    suspend fun updateDefaultViewport(viewport: PreviewViewport) {
        dataStore.edit { it[KEY_VIEWPORT] = viewport.name }
    }

    suspend fun updatePreviewJs(enabled: Boolean) {
        dataStore.edit { it[KEY_PREVIEW_JS] = enabled }
    }

    suspend fun updateConsoleAutoOpen(enabled: Boolean) {
        dataStore.edit { it[KEY_CONSOLE_AUTO] = enabled }
    }

    suspend fun updateExecutionApiUrl(url: String) {
        dataStore.edit { it[KEY_EXECUTION_URL] = url.trim() }
    }

    suspend fun updateApkBuildServerUrl(url: String) {
        dataStore.edit { it[KEY_APK_SERVER_URL] = url.trim() }
    }

    suspend fun updateDefaultPackagePrefix(prefix: String) {
        dataStore.edit { it[KEY_PKG_PREFIX] = prefix.trim() }
    }

    suspend fun updateProjectsSearch(query: String) {
        dataStore.edit { it[KEY_PROJECTS_SEARCH] = query }
    }

    suspend fun updateProjectsFilterLang(langId: String?) {
        dataStore.edit { it[KEY_PROJECTS_FILTER_LANG] = langId.orEmpty() }
    }

    suspend fun updateLastEditorTab(tabName: String) {
        dataStore.edit { it[KEY_LAST_EDITOR_TAB] = tabName }
    }

    suspend fun updateExplorerPinnedOpen(pinned: Boolean) {
        dataStore.edit { it[KEY_EXPLORER_PINNED] = pinned }
    }

    suspend fun recordRecentCommand(commandId: String) {
        dataStore.edit { prefs ->
            val current = (prefs[KEY_RECENT_COMMANDS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != commandId }
            prefs[KEY_RECENT_COMMANDS] = (listOf(commandId) + current).take(8).joinToString(",")
        }
    }

    suspend fun updateHasSeenIntro(seen: Boolean) {
        dataStore.edit { it[KEY_HAS_SEEN_INTRO] = seen }
    }

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_MOTION = stringPreferencesKey("motion_preference")
        private val KEY_FONT_SIZE = intPreferencesKey("editor_font_size")
        private val KEY_TAB_SIZE = intPreferencesKey("editor_tab_size")
        private val KEY_WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
        private val KEY_LINE_NUMBERS = booleanPreferencesKey("editor_line_numbers")
        private val KEY_AUTO_INDENT = booleanPreferencesKey("editor_auto_indent")
        private val KEY_AUTO_SAVE = booleanPreferencesKey("editor_auto_save")
        private val KEY_VIEWPORT = stringPreferencesKey("preview_viewport")
        private val KEY_PREVIEW_JS = booleanPreferencesKey("preview_js")
        private val KEY_CONSOLE_AUTO = booleanPreferencesKey("preview_console_auto")
        private val KEY_EXECUTION_URL = stringPreferencesKey("execution_api_url")
        private val KEY_APK_SERVER_URL = stringPreferencesKey("apk_build_server_url")
        private val KEY_PKG_PREFIX = stringPreferencesKey("default_package_prefix")
        private val KEY_PROJECTS_SEARCH = stringPreferencesKey("projects_last_search")
        private val KEY_PROJECTS_FILTER_LANG = stringPreferencesKey("projects_last_filter_lang")
        private val KEY_LAST_EDITOR_TAB = stringPreferencesKey("last_editor_tab")
        private val KEY_EXPLORER_PINNED = booleanPreferencesKey("explorer_pinned_open")
        private val KEY_RECENT_COMMANDS = stringPreferencesKey("recent_command_ids")
        private val KEY_HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
    }
}
