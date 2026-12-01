package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "desi_jarvis_prefs"
)

enum class AssistantLanguage(val label: String, val localeTag: String) {
    HINGLISH("Hinglish", "hi-IN"),
    HINDI("Hindi", "hi-IN"),
    ENGLISH("English", "en-IN")
}

data class JarvisPreferences(
    val safeModeEnabled: Boolean = true,
    val requireConfirmationForActions: Boolean = true,
    val voiceOutputEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val language: AssistantLanguage = AssistantLanguage.HINGLISH,
    val preferredVoiceName: String = "",
    val speechPitch: Float = 0.88f,
    val speechRate: Float = 1.0f
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val SAFE_MODE = booleanPreferencesKey("safe_mode_enabled")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_confirmation")
        val VOICE_OUTPUT = booleanPreferencesKey("voice_output_enabled")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val LANGUAGE = stringPreferencesKey("assistant_language")
        val VOICE_NAME = stringPreferencesKey("preferred_voice_name")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
    }

    val preferences: Flow<JarvisPreferences> = context.jarvisDataStore.data.map { prefs ->
        val langName = prefs[Keys.LANGUAGE] ?: AssistantLanguage.HINGLISH.name
        val lang = runCatching { AssistantLanguage.valueOf(langName) }
            .getOrDefault(AssistantLanguage.HINGLISH)

        JarvisPreferences(
            safeModeEnabled = prefs[Keys.SAFE_MODE] ?: true,
            requireConfirmationForActions = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            voiceOutputEnabled = prefs[Keys.VOICE_OUTPUT] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
            language = lang,
            preferredVoiceName = prefs[Keys.VOICE_NAME] ?: "",
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 0.88f,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f
        )
    }

    suspend fun setSafeMode(enabled: Boolean) {
        context.jarvisDataStore.edit {
            it[Keys.SAFE_MODE] = enabled
            if (enabled) {
                it[Keys.REQUIRE_CONFIRMATION] = true
            }
        }
    }

    suspend fun setRequireConfirmation(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.REQUIRE_CONFIRMATION] = enabled }
    }

    suspend fun setVoiceOutput(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.VOICE_OUTPUT] = enabled }
    }

    suspend fun setWakeWord(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD] = enabled }
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.jarvisDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setPreferredVoice(voiceName: String) {
        context.jarvisDataStore.edit { it[Keys.VOICE_NAME] = voiceName }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.4f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.5f) }
    }
}
