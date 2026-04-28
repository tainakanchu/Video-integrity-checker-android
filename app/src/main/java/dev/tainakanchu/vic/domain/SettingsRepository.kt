package dev.tainakanchu.vic.domain

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val extensions: Set<String> = DEFAULT_EXTENSIONS,
    val checkLastFrame: Boolean = false,
    val skipAlreadyChecked: Boolean = true,
    val excludeHiddenFiles: Boolean = true,
) {
    companion object {
        val DEFAULT_EXTENSIONS: Set<String> = setOf(
            "mp4", "mov", "m4v", "insv", "lrv", "360",
        )
        val EXCLUDED_FILENAMES: Set<String> = setOf(
            ".ds_store", "thumbs.db", "desktop.ini",
        )
    }
}

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vic_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private fun load(): AppSettings {
        val ext = prefs.getStringSet(KEY_EXTENSIONS, AppSettings.DEFAULT_EXTENSIONS)
            ?: AppSettings.DEFAULT_EXTENSIONS
        return AppSettings(
            extensions = ext.map { it.lowercase() }.toSet(),
            checkLastFrame = prefs.getBoolean(KEY_CHECK_LAST_FRAME, false),
            skipAlreadyChecked = prefs.getBoolean(KEY_SKIP_ALREADY_CHECKED, true),
            excludeHiddenFiles = prefs.getBoolean(KEY_EXCLUDE_HIDDEN, true),
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value)
        prefs.edit {
            putStringSet(KEY_EXTENSIONS, next.extensions.map { it.lowercase() }.toSet())
            putBoolean(KEY_CHECK_LAST_FRAME, next.checkLastFrame)
            putBoolean(KEY_SKIP_ALREADY_CHECKED, next.skipAlreadyChecked)
            putBoolean(KEY_EXCLUDE_HIDDEN, next.excludeHiddenFiles)
        }
        _state.value = next
    }

    private companion object {
        const val KEY_EXTENSIONS = "extensions"
        const val KEY_CHECK_LAST_FRAME = "check_last_frame"
        const val KEY_SKIP_ALREADY_CHECKED = "skip_already_checked"
        const val KEY_EXCLUDE_HIDDEN = "exclude_hidden_files"
    }
}
