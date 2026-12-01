package com.example.data.ai

import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.AssistantLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAssistantRepo"

class GeminiAssistantRepository {

    private val intentSchema = Schema.obj(
        properties = mapOf(
            "intent" to Schema.enumeration(
                values = AssistantIntentType.entries.map { it.name },
                description = "The classified user intent"
            ),
            "target" to Schema.string(
                description = "City name for WEATHER, topic for NEWS, app name for OPEN_APP, or search query for GOOGLE_SEARCH / YOUTUBE_SEARCH / WIKI_INFO. Empty string if not applicable."
            ),
            "numberParam" to Schema.integer(
                description = "Volume percentage 0..100 when intent is VOLUME_SET, otherwise -1",
                nullable = true
            )
        ),
        optionalProperties = listOf("numberParam")
    )

    private val routerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.1f
                responseMimeType = "application/json"
                responseSchema = intentSchema
            },
            systemInstruction = content {
                text(
                    "Classify the user's Hindi, Hinglish, or English command into one intent. " +
                        "Use WEATHER if asking about weather/mausam/temperature. " +
                        "Use NEWS if asking for news/khabar/headlines. " +
                        "Use YOUTUBE_SEARCH if user wants to search or play something on YouTube. " +
                        "Use GOOGLE_SEARCH if user explicitly wants to search on Google or look up live web links. " +
                        "Use WIKI_INFO if user asks 'who is / what is / kaun hai / kya hai' factual encyclopedia knowledge that benefits from live Wikipedia verification. " +
                        "Use BATTERY_STATUS, FLASHLIGHT_ON, FLASHLIGHT_OFF, OPEN_APP, VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE, VOLUME_UNMUTE, VOLUME_SET, CONNECTIVITY_STATUS, DATE_TIME for phone controls. " +
                        "Use CHAT for general questions, explanations, coding, advice, jokes, translations, or conversation."
                )
            }
        )
    }

    private fun buildChatModel(language: AssistantLanguage) = Firebase.ai.generativeModel(
        modelName = "gemini-3.8-flash",
        generationConfig = generationConfig {
            temperature = 0.7f
            maxOutputTokens = 1024
        },
        systemInstruction = content {
            text(
                "You are DESI JARVIS, an intelligent, respectful, futuristic Indian AI personal assistant. " +
                    "Preferred language mode: ${language.label}. " +
                    "If user writes in Hindi, respond in clear Hindi; if Hinglish, respond in natural friendly Hinglish; if English, respond in crisp English. " +
                    "Keep responses clear, helpful, accurate, and easy to listen to via voice (avoid excessive markdown symbols). " +
                    "Never claim to have modified Android OS, files, contacts, or photos. Always respect user privacy and Safe Mode."
            )
        }
    )

    suspend fun classifyIntent(userPrompt: String): ParsedCommand {
        return try {
            val response = withTimeout(30_000L) {
                routerModel.generateContent(userPrompt)
            }
            val jsonText = response.text ?: return ParsedCommand(AssistantIntentType.CHAT)
            val obj = JSONObject(jsonText)
            val intentName = obj.optString("intent", AssistantIntentType.CHAT.name)
            val intent = runCatching { AssistantIntentType.valueOf(intentName) }
                .getOrDefault(AssistantIntentType.CHAT)
            val target = obj.optString("target", "").trim()
            val num = if (obj.has("numberParam") && !obj.isNull("numberParam")) {
                obj.optInt("numberParam", -1).takeIf { it in 0..100 }
            } else {
                null
            }
            ParsedCommand(intent = intent, target = target, numberParam = num)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Intent router fallback to CHAT: ${e.message}")
            ParsedCommand(AssistantIntentType.CHAT)
        }
    }

    suspend fun streamChatResponse(
        userMessage: String,
        recentHistory: List<ChatMessageEntity>,
        language: AssistantLanguage,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val chatHistory = mutableListOf<Content>()
            for (msg in recentHistory.takeLast(12)) {
                if (msg.isError || msg.text.isBlank()) continue
                if (msg.sender == "USER") {
                    chatHistory.add(content("user") { text(msg.text) })
                } else if (msg.sender == "JARVIS") {
                    chatHistory.add(content("model") { text(msg.text) })
                }
            }

            val model = buildChatModel(language)
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()

            withTimeout(60_000L) {
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        onChunk(accumulated.toString())
                    }
                }
            }

            val finalReply = accumulated.toString().trim()
            if (finalReply.isBlank()) {
                Result.failure(IllegalStateException("Gemini AI returned an empty response."))
            } else {
                Result.success(finalReply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out", e)
            Result.failure(IllegalStateException("AI response timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini chat error", e)
            Result.failure(e)
        }
    }

    suspend fun summarizeContext(
        instructionPrompt: String,
        language: AssistantLanguage
    ): Result<String> {
        return try {
            val model = buildChatModel(language)
            val response = withTimeout(45_000L) {
                model.generateContent(instructionPrompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("Empty summary response from Gemini."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("AI summary timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini summary error", e)
            Result.failure(e)
        }
    }
}
