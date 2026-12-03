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
    val tags: Map<String, String>?,
)

fun createOverpassService(): OverpassService {
    val retrofit = Retrofit.Builder()
        .baseUrl("https://overpass-api.de/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(OverpassService::class.java)
}

/** Mosques within [radiusMeters] of a point (Overpass QL). */
fun mosquesQuery(lat: Double, lon: Double, radiusMeters: Int = 5000): String =
    "[out:json];node[amenity=place_of_worship][religion=muslim](around:$radiusMeters,$lat,$lon);out;"

/** Halal restaurants / food shops within [radiusMeters] of a point. */
fun halalFoodQuery(lat: Double, lon: Double, radiusMeters: Int = 5000): String =
    "[out:json];(node[amenity=restaurant][diet:halal=yes](around:$radiusMeters,$lat,$lon);" +
        "node[amenity=fast_food][diet:halal=yes](around:$radiusMeters,$lat,$lon);" +
        "node[shop=butcher][diet:halal=yes](around:$radiusMeters,$lat,$lon););out;"

/**
 * Gemini API for the Islamic AI assistant. The web app's assistant runs
 * server-side; on Android the user enters their own free Gemini API key in
 * Settings (Google AI Studio). Answers must stay in Bangla and cite
 * Quran/Hadith sources, with a scholar-referral disclaimer.
 */
interface GeminiService {
    @retrofit2.http.POST("v1beta/models/gemini-1.5-flash:generateContent")
    suspend fun generate(
        @retrofit2.http.Query("key") apiKey: String,
        @retrofit2.http.Body body: GeminiRequest,
    ): GeminiResponse
}

data class GeminiRequest(val contents: List<GeminiContent>)
data class GeminiContent(val parts: List<GeminiPart>)
data class GeminiPart(val text: String)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)
data class GeminiCandidate(val content: GeminiContent?)
