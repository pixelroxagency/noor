package io.pixelrox.noor.data

import io.pixelrox.noor.data.api.GeminiContent
import io.pixelrox.noor.data.api.GeminiPart
import io.pixelrox.noor.data.api.GeminiRequest
import io.pixelrox.noor.data.api.GeminiService
import java.io.IOException
import kotlinx.coroutines.flow.first
import retrofit2.HttpException

/**
 * Islamic AI assistant backed by Gemini. The user enters their own free
 * Gemini API key in Settings (Google AI Studio); the key stays on the
 * device. Answers are requested in Bangla, grounded in Quran and Hadith
 * with references, plus a scholar-referral disclaimer.
 *
 * Why the assistant stopped working (reported 2026-12-03, "hello" ->
 * generic "no answer" error despite a saved key): the service was
 * hard-coded to "gemini-1.5-flash", a model Google retired — every call
 * failed with HTTP 404, and the UI swallowed the real reason. This now:
 *  - tries current models in order: gemini-3.5-flash (also used by the
 *    portfolio n8n workflow), then gemini-2.5-flash-lite, then
 *    gemini-2.0-flash, moving on when a model answers 404;
 *  - throws a typed [AssistantException] so the UI can tell the user the
 *    real cause (bad key, no internet, quota, safety block) instead of
 *    one generic line for every failure.
 */
class AssistantException(val kind: Kind) : IllegalStateException(kind.name) {
    enum class Kind {
        NO_KEY,
        INVALID_KEY,
        NO_INTERNET,
        RATE_LIMITED,
        MODEL_UNAVAILABLE,
        BLOCKED,
        UNKNOWN,
    }
}

class AssistantRepository(
    private val gemini: GeminiService,
    private val settings: SettingsRepository,
) {

    suspend fun ask(question: String): String {
        val apiKey = settings.settings.first().geminiApiKey.trim()
        if (apiKey.isBlank()) {
            throw AssistantException(AssistantException.Kind.NO_KEY)
        }
        val prompt = """
            You are Noor, a helpful Islamic assistant for a Bengali-speaking Muslim user.
            Answer the following question IN BANGLA (Bengali script), in a warm and respectful tone.
            - Ground every answer in the Quran and authentic Hadith wherever possible, and cite the
              source clearly (surah name and ayah number, or hadith book and number).
            - If a matter has different scholarly opinions, mention the main opinions briefly
              without taking a harsh stance.
            - If you are unsure, say so honestly instead of guessing.
            - End with this line: "গুরুত্বপূর্ণ ধর্মীয় সিদ্ধান্তের জন্য অনুগ্রহ করে একজন যোগ্য আলেমের পরামর্শ নিন।"
            Question: $question
        """.trimIndent()
        val body = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
        )
        var sawSafetyBlock = false
        for (model in MODELS) {
            try {
                val response = gemini.generate(model = model, apiKey = apiKey, body = body)
                val candidate = response.candidates?.firstOrNull()
                if (candidate?.finishReason == "SAFETY") sawSafetyBlock = true
                val text = candidate?.content?.parts?.firstOrNull()?.text?.trim()
                if (!text.isNullOrBlank()) return text
                // Empty reply from this model: try the next one.
            } catch (e: HttpException) {
                when (e.code()) {
                    // Bad / restricted / disabled key: no other model will help.
                    400, 401, 403 -> throw AssistantException(AssistantException.Kind.INVALID_KEY)
                    429 -> throw AssistantException(AssistantException.Kind.RATE_LIMITED)
                    // Model retired or unknown to this key: try the next model.
                    404 -> continue
                    else -> throw AssistantException(AssistantException.Kind.UNKNOWN)
                }
            } catch (_: IOException) {
                throw AssistantException(AssistantException.Kind.NO_INTERNET)
            }
        }
        throw AssistantException(
            if (sawSafetyBlock) AssistantException.Kind.BLOCKED
            else AssistantException.Kind.MODEL_UNAVAILABLE,
        )
    }

    companion object {
        // Current models, cheapest first. gemini-1.5-flash is deliberately
        // NOT in this list: Google retired it, which broke the assistant.
        private val MODELS = listOf(
            "gemini-3.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash",
        )
    }
}
