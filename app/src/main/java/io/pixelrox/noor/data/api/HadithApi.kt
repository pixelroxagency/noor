package io.pixelrox.noor.data.api

import com.google.gson.annotations.SerializedName
import io.pixelrox.noor.data.model.Hadith
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Open hadith dataset (fawazahmed0/hadith-api) via the jsDelivr CDN — the
 * same source the web app uses. One JSON file per hadith number:
 *
 *   https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/{lang}-{book}/{number}.json
 *
 * Languages: ara (Arabic), ben (Bengali), eng (English).
 * Books: bukhari, muslim, abudawud, tirmidhi, nasai, ibnmajah, malik, nawawi.
 *
 * A few hadiths (e.g. Nawawi #10) have no Bengali translation in this
 * collection — those show the English translation instead (labelled as a
 * fallback in the UI), exactly like the web app.
 */
interface HadithService {
    @GET("editions/ara-{book}/{number}.json")
    suspend fun getArabic(
        @Path("book") book: String,
        @Path("number") number: Int,
    ): HadithDto

    @GET("editions/ben-{book}/{number}.json")
    suspend fun getBengali(
        @Path("book") book: String,
        @Path("number") number: Int,
    ): HadithDto

    @GET("editions/eng-{book}/{number}.json")
    suspend fun getEnglish(
        @Path("book") book: String,
        @Path("number") number: Int,
    ): HadithDto
}

data class HadithDto(
    val hadithnumber: Int?,
    val text: String?,
    val grade: String?,
    @SerializedName("reference") val reference: Any? = null,
)

fun createHadithService(): HadithService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(HadithService::class.java)
}

/** Overpass API (OpenStreetMap) for nearby mosques + halal food places. */
interface OverpassService {
    @GET("api/interpreter")
    suspend fun query(
        @retrofit2.http.Query("data") data: String,
    ): OverpassResponse
}

data class OverpassResponse(val elements: List<OverpassElement>)
data class OverpassElement(
    val type: String,
    val id: Long,
    val lat: Double?,
    val lon: Double?,
    val center: OverpassCenter? = null, // ways return their centre here (out center)
    val tags: Map<String, String>?,
)
data class OverpassCenter(val lat: Double, val lon: Double)

private fun overpassClient(): okhttp3.OkHttpClient {
    // overpass-api.de rejects requests without a meaningful User-Agent
    // (HTTP 406) — the old client sent OkHttp's default UA and every
    // mosque/halal request failed. 30 s timeouts: Overpass is slow, and
    // the 10 s default cut slow queries off on a weak connection.
    return okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "Noor/1.0 (Android; +https://pixelrox.com)")
                    .build(),
            )
        }
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

fun createOverpassService(): OverpassService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://overpass-api.de/")
        .client(overpassClient())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(OverpassService::class.java)
}

/**
 * Fallback mirror: overpass-api.de is often at capacity (HTTP 502 "all
 * query workers are busy"), so a failed primary request is retried here
 * before the screen shows an error.
 */
fun createOverpassMirrorService(): OverpassService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://overpass.private.coffee/")
        .client(overpassClient())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(OverpassService::class.java)
}

/** Mosques within [radiusMeters] of a point (Overpass QL). */
fun mosquesQuery(lat: Double, lon: Double, radiusMeters: Int = 5000): String =
    "[out:json][timeout:25];(node[amenity=place_of_worship][religion=muslim]" +
        "(around:$radiusMeters,$lat,$lon);way[amenity=place_of_worship]" +
        "[religion=muslim](around:$radiusMeters,$lat,$lon););out center;"

/** Halal restaurants / food shops within [radiusMeters] of a point. */
fun halalFoodQuery(lat: Double, lon: Double, radiusMeters: Int = 5000): String =
    // NOTE: the tag key MUST be quoted — ["diet:halal"="yes"]. The
    // unquoted form [diet:halal=yes] is a parse error on Overpass
    // ("':' found") and every halal request failed with HTTP 400
    // (verified 2026-12-03). Ways are included: many restaurants are
    // mapped as buildings, not nodes.
    "[out:json][timeout:25];(node[amenity=restaurant][\"diet:halal\"=\"yes\"]" +
        "(around:$radiusMeters,$lat,$lon);node[amenity=fast_food][\"diet:halal\"=\"yes\"]" +
        "(around:$radiusMeters,$lat,$lon);node[shop=butcher][\"diet:halal\"=\"yes\"]" +
        "(around:$radiusMeters,$lat,$lon);way[amenity=restaurant][\"diet:halal\"=\"yes\"]" +
        "(around:$radiusMeters,$lat,$lon);way[amenity=fast_food][\"diet:halal\"=\"yes\"]" +
        "(around:$radiusMeters,$lat,$lon);way[shop=butcher][\"diet:halal\"=\"yes\"]" +
        "(around:$radiusMeters,$lat,$lon););out center;"

/**
 * Gemini API for the Islamic AI assistant. The web app's assistant runs
 * server-side; on Android the user enters their own free Gemini API key in
 * Settings (Google AI Studio). Answers must stay in Bangla and cite
 * Quran/Hadith sources, with a scholar-referral disclaimer.
 *
 * The model is a path parameter, NOT hard-coded: the old hard-coded
 * "gemini-1.5-flash" was retired by Google, so every call to it failed
 * with 404 and the assistant showed only the generic "no answer" error
 * even with a valid key (reported 2026-12-03). The repository now tries
 * current models in order — see AssistantRepository.
 */
interface GeminiService {
    @retrofit2.http.POST("v1beta/models/{model}:generateContent")
    suspend fun generate(
        @retrofit2.http.Path("model") model: String,
        @retrofit2.http.Query("key") apiKey: String,
        @retrofit2.http.Body body: GeminiRequest,
    ): GeminiResponse
}

data class GeminiRequest(val contents: List<GeminiContent>)
data class GeminiContent(val parts: List<GeminiPart>)
data class GeminiPart(val text: String)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)
data class GeminiCandidate(val content: GeminiContent?, val finishReason: String? = null)
