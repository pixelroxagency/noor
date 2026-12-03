package io.pixelrox.noor.data.api

import com.google.gson.annotations.SerializedName
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.data.model.SurahInfo
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * AlQuran Cloud API (api.alquran.cloud) — the same source the web app uses
 * for in-app Quran reading (NOT external links).
 *
 * - Surah list: GET /v1/surah
 * - Surah Arabic + Bengali: GET /v1/surah/{n}/editions/quran-uthmani,bn.bengali
 * - Surah audio (Mishary Rashid Alafasy): GET /v1/surah/{n}/ar.alafasy
 *   (each ayah has an `audio` URL; the CDN pattern is
 *   https://cdn.islamic.network/quran/audio/128/ar.alafasy/{globalAyah}.mp3)
 * - Tafsir (Quran.com v4): GET
 *   https://api.quran.com/api/v4/tafsirs/{381|169}/by_ayah/{surah}:{ayah}
 *   381 = Bengali Fathul Majid, 169 = English Ibn Kathir (abridged, fallback).
 * - Word-by-word: GET
 *   https://api.quran.com/api/v4/verses/by_chapter/{n}?words=true
 *   &word_fields=text_uthmani,translation,transliteration
 *   &translations=20 (Bengali) — per-word audio comes from verses.quran.com.
 */
interface QuranService {
    @GET("v1/surah")
    suspend fun getSurahList(): SurahListResponse

    @GET("v1/surah/{number}/editions/quran-uthmani,bn.bengali")
    suspend fun getSurahWithBengali(
        @Path("number") number: Int,
    ): SurahEditionsResponse

    @GET("v1/surah/{number}/ar.alafasy")
    suspend fun getSurahAudio(
        @Path("number") number: Int,
    ): SurahAudioResponse

    /** Full-Quran Arabic text search. Returns matches with surah + ayah. */
    @GET("v1/search/{keyword}")
    suspend fun searchAyahs(
        @Path("keyword") keyword: String,
    ): AyahSearchResponse
}

data class SurahListResponse(val data: List<SurahDto>)
data class SurahDto(
    val number: Int,
    val name: String,
    val englishName: String,
    val englishNameTranslation: String,
    val revelationType: String,
    val numberOfAyahs: Int,
)

data class SurahEditionsResponse(val data: List<SurahEditionDto>)
data class SurahEditionDto(
    val number: Int,
    val ayahs: List<AyahDto>,
)

data class AyahDto(
    val number: Int,
    val numberInSurah: Int,
    val text: String,
)

data class SurahAudioResponse(val data: SurahAudioDto)
data class SurahAudioDto(val ayahs: List<AudioAyahDto>)
data class AudioAyahDto(
    val numberInSurah: Int,
    val audio: String,
)

data class AyahSearchResponse(val data: AyahSearchData)
data class AyahSearchData(val count: Int, val matches: List<AyahSearchMatch>)
data class AyahSearchMatch(
    val number: Int,
    val text: String,
    val numberInSurah: Int,
    val surah: SearchSurahDto,
)
data class SearchSurahDto(
    val number: Int,
    val englishName: String,
    val name: String,
)

fun SurahDto.toSurahInfo() = SurahInfo(
    number = number,
    nameArabic = name,
    nameEnglish = englishName,
    nameEnglishTranslation = englishNameTranslation,
    revelationType = revelationType,
    ayahCount = numberOfAyahs,
)

/** Merge the Arabic + Bengali editions into [Ayah] models. */
fun mergeSurahEditions(editions: List<SurahEditionDto>, audio: SurahAudioDto?): List<Ayah> {
    val arabic = editions.getOrNull(0)?.ayahs.orEmpty()
    val bengali = editions.getOrNull(1)?.ayahs.orEmpty()
    val audioByNumber = audio?.ayahs?.associateBy { it.numberInSurah }.orEmpty()
    return arabic.mapIndexed { index, a ->
        Ayah(
            number = a.numberInSurah,
            numberInQuran = a.number,
            arabic = a.text,
            bengali = bengali.getOrNull(index)?.text.orEmpty(),
            audioUrl = audioByNumber[a.numberInSurah]?.audio
                ?: "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${a.number}.mp3",
        )
    }
}

interface TafsirService {
    @GET("api/v4/tafsirs/{tafsirId}/by_ayah/{ayahKey}")
    suspend fun getTafsir(
        @Path("tafsirId") tafsirId: Int,
        @Path("ayahKey") ayahKey: String, // e.g. "2:255"
    ): TafsirResponse
}

data class TafsirResponse(val tafsir: TafsirDto?)
data class TafsirDto(val text: String?)

interface WordByWordService {
    @GET("api/v4/verses/by_chapter/{chapter}")
    suspend fun getVerses(
        @Path("chapter") chapter: Int,
        @retrofit2.http.Query("words") words: Boolean = true,
        @retrofit2.http.Query("word_fields") wordFields: String =
            "text_uthmani,translation,transliteration",
        @retrofit2.http.Query("translations") translations: Int = 20,
        @retrofit2.http.Query("per_page") perPage: Int = 300,
    ): VersesResponse
}

data class VersesResponse(val verses: List<VerseDto>)
data class VerseDto(
    val id: Int,
    @SerializedName("verse_key") val verseKey: String,
    val words: List<WordDto>?,
)
data class WordDto(
    @SerializedName("text_uthmani") val textUthmani: String?,
    val translation: WordTranslationDto?,
    val transliteration: WordTranslationDto?,
    val audio: WordAudioDto?,
)
data class WordTranslationDto(val text: String?)
data class WordAudioDto(val url: String?)

fun createQuranService(): QuranService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://api.alquran.cloud/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(QuranService::class.java)
}

fun createTafsirService(): TafsirService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://api.quran.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(TafsirService::class.java)
}

fun createWordByWordService(): WordByWordService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://api.quran.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(WordByWordService::class.java)
}
