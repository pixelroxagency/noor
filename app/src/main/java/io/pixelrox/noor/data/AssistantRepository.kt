package io.pixelrox.noor.data

import io.pixelrox.noor.data.api.GeminiContent
import io.pixelrox.noor.data.api.GeminiPart
import io.pixelrox.noor.data.api.GeminiRequest
import io.pixelrox.noor.data.api.GeminiService
import kotlinx.coroutines.flow.first

/**
 * Islamic AI assistant backed by Gemini 1.5 Flash. The user enters their
 * own free Gemini API key in Settings (Google AI Studio); the key stays
 * on the device. Answers are requested in Bangla, grounded in Quran and
 * Hadith with references, plus a scholar-referral disclaimer.
 *
 * Throws [IllegalStateException] with a clear message when no API key is
 * set — the UI shows the setup prompt in that case.
 */
class AssistantRepository(
    private val gemini: GeminiService,
    private val settings: SettingsRepository,
) {

    suspend fun ask(question: String): String {
        val apiKey = settings.settings.first().geminiApiKey.trim()
        if (apiKey.isBlank()) {
            throw IllegalStateException("NO_API_KEY")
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
        val response = gemini.generate(
            apiKey = apiKey,
            body = GeminiRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
            ),
        )
        val text = response.candidates
            ?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
        if (text.isNullOrBlank()) {
            throw IllegalStateException("EMPTY_RESPONSE")
        }
        return text
    }
}
