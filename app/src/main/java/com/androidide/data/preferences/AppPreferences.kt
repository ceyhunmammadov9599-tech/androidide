package com.androidide.data.preferences

import android.content.Context
import android.os.Environment
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.androidide.data.ai.GeminiModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "androidide_prefs")

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val KEY_GEMINI_API_KEY   = stringPreferencesKey("gemini_api_key")
        val KEY_GEMINI_MODEL     = stringPreferencesKey("gemini_model")
        val KEY_FONT_SIZE        = intPreferencesKey("font_size")
        val KEY_THEME            = stringPreferencesKey("theme")
        val KEY_WORD_WRAP        = booleanPreferencesKey("word_wrap")
        val KEY_LINE_NUMBERS     = booleanPreferencesKey("line_numbers")
        val KEY_RECENT_FILES     = stringPreferencesKey("recent_files")
        val KEY_AGENT_MODE       = booleanPreferencesKey("agent_mode")
        val KEY_WORKSPACE_PATH   = stringPreferencesKey("workspace_path")
        // New keys
        val KEY_GIT_USER_NAME    = stringPreferencesKey("git_user_name")
        val KEY_GIT_USER_EMAIL   = stringPreferencesKey("git_user_email")
        val KEY_AGENT_MEMORY     = stringPreferencesKey("agent_memory")
        val KEY_TERMINAL_TABS    = stringPreferencesKey("terminal_tabs")
        val KEY_SSH_HOST         = stringPreferencesKey("ssh_host")
        val KEY_SSH_USER         = stringPreferencesKey("ssh_user")
        val KEY_SSH_PORT         = intPreferencesKey("ssh_port")
        val KEY_AUTO_COMPLETE    = booleanPreferencesKey("auto_complete")
        val KEY_PROJECT_TEMPLATE = stringPreferencesKey("project_template")
    }

    private fun defaultWorkspace() =
        "${Environment.getExternalStorageDirectory().absolutePath}/AndroidIDE/workspace"

    val geminiApiKey:  Flow<String>      = pref { it[KEY_GEMINI_API_KEY]  ?: "" }
    val geminiModel:   Flow<GeminiModel> = pref { GeminiModel.fromId(it[KEY_GEMINI_MODEL] ?: GeminiModel.FLASH_LITE.id) }
    val fontSize:      Flow<Int>         = pref { it[KEY_FONT_SIZE]        ?: 14 }
    val theme:         Flow<String>      = pref { it[KEY_THEME]            ?: "DARK" }
    val wordWrap:      Flow<Boolean>     = pref { it[KEY_WORD_WRAP]        ?: false }
    val lineNumbers:   Flow<Boolean>     = pref { it[KEY_LINE_NUMBERS]     ?: true }
    val agentMode:     Flow<Boolean>     = pref { it[KEY_AGENT_MODE]       ?: true }
    val workspacePath: Flow<String>      = pref { it[KEY_WORKSPACE_PATH]   ?: defaultWorkspace() }
    val gitUserName:   Flow<String>      = pref { it[KEY_GIT_USER_NAME]    ?: "" }
    val gitUserEmail:  Flow<String>      = pref { it[KEY_GIT_USER_EMAIL]   ?: "" }
    val agentMemory:   Flow<String>      = pref { it[KEY_AGENT_MEMORY]     ?: "" }
    val autoComplete:  Flow<Boolean>     = pref { it[KEY_AUTO_COMPLETE]    ?: true }
    val sshHost:       Flow<String>      = pref { it[KEY_SSH_HOST]         ?: "" }
    val sshUser:       Flow<String>      = pref { it[KEY_SSH_USER]         ?: "" }
    val sshPort:       Flow<Int>         = pref { it[KEY_SSH_PORT]         ?: 22 }

    val recentFiles: Flow<List<String>> = pref { prefs ->
        val raw = prefs[KEY_RECENT_FILES] ?: ""
        if (raw.isBlank()) emptyList() else raw.split(",").filter { it.isNotBlank() }
    }

    private fun <T> pref(mapper: (Preferences) -> T): Flow<T> =
        context.dataStore.data.catch { emit(emptyPreferences()) }.map(mapper)

    suspend fun setGeminiApiKey(key: String)    = edit { it[KEY_GEMINI_API_KEY]  = key }
    suspend fun setGeminiModel(m: GeminiModel)  = edit { it[KEY_GEMINI_MODEL]    = m.id }
    suspend fun setFontSize(s: Int)             = edit { it[KEY_FONT_SIZE]       = s.coerceIn(10, 32) }
    suspend fun setTheme(t: String)             = edit { it[KEY_THEME]           = t }
    suspend fun setWordWrap(v: Boolean)         = edit { it[KEY_WORD_WRAP]       = v }
    suspend fun setLineNumbers(v: Boolean)      = edit { it[KEY_LINE_NUMBERS]    = v }
    suspend fun setAgentMode(v: Boolean)        = edit { it[KEY_AGENT_MODE]      = v }
    suspend fun setWorkspacePath(p: String)     = edit { it[KEY_WORKSPACE_PATH]  = p }
    suspend fun setGitUserName(n: String)       = edit { it[KEY_GIT_USER_NAME]   = n }
    suspend fun setGitUserEmail(e: String)      = edit { it[KEY_GIT_USER_EMAIL]  = e }
    suspend fun setAgentMemory(m: String)       = edit { it[KEY_AGENT_MEMORY]    = m }
    suspend fun setAutoComplete(v: Boolean)     = edit { it[KEY_AUTO_COMPLETE]   = v }
    suspend fun setSshHost(h: String)           = edit { it[KEY_SSH_HOST]        = h }
    suspend fun setSshUser(u: String)           = edit { it[KEY_SSH_USER]        = u }
    suspend fun setSshPort(p: Int)              = edit { it[KEY_SSH_PORT]        = p }

    suspend fun addRecentFile(path: String) = edit { prefs ->
        val current = (prefs[KEY_RECENT_FILES] ?: "")
            .split(",").filter { it.isNotBlank() }.toMutableList()
        current.remove(path)
        current.add(0, path)
        prefs[KEY_RECENT_FILES] = current.take(20).joinToString(",")
    }

    suspend fun appendAgentMemory(note: String) {
        val current = context.dataStore.data.catch { emit(emptyPreferences()) }
            .map { it[KEY_AGENT_MEMORY] ?: "" }
            .let { flow ->
                var v = ""
                flow.collect { v = it }
                v
            }
        val updated = if (current.isBlank()) note
        else "$current\n• $note"
        edit { it[KEY_AGENT_MEMORY] = updated.takeLast(4000) }
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) =
        context.dataStore.edit(block)
}
