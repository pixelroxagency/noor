package io.pixelrox.noor.data.api

import com.google.gson.annotations.SerializedName
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.data.model.PrayerDay
import io.pixelrox.noor.data.model.SurahInfo
import java.time.LocalDate
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Aladhan prayer-times API (api.aladhan.com) — the same source the web app
 * uses. Method 1 = University of Islamic Sciences, Karachi, labelled
 * "Islamic Foundation Bangladesh" in the web app. school: 0 = standard
 * (Shafi'i — also Ahl-e-Hadith), 1 = Hanafi.
 */
interface AladhanService {
    @GET("v1/timings/{date}")
    suspend fun getDayTimings(
        @Path("date") date: String, // dd-MM-yyyy
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int,
        @Query("school") school: Int,
    ): AladhanDayResponse

    @GET("v1/calendar/{year}/{month}")
    suspend fun getMonthCalendar(
        @Path("year") year: Int,
        @Path("month") month: Int,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int,
        @Query("school") school: Int,
    ): AladhanMonthResponse

    @GET("v1/asmaAlHusna")
    suspend fun getAsmaAlHusna(): AsmaResponse
}

data class AladhanDayResponse(val data: AladhanDayData)
data class AladhanMonthResponse(val data: List<AladhanDayData>)

data class AladhanDayData(
    val timings: AladhanTimings,
    val date: AladhanDate,
)

data class AladhanTimings(
    @SerializedName("Fajr") val fajr: String,
    @SerializedName("Sunrise") val sunrise: String,
    @SerializedName("Dhuhr") val dhuhr: String,
    @SerializedName("Asr") val asr: String,
    @SerializedName("Maghrib") val maghrib: String,
    @SerializedName("Isha") val isha: String,
)

data class AladhanDate(
    val gregorian: AladhanGregorian,
    val hijri: AladhanHijri,
)

data class AladhanGregorian(val date: String) // dd-MM-yyyy
data class AladhanHijri(
    val day: String,
    val month: AladhanHijriMonth,
    val year: String,
    val weekday: AladhanHijriWeekday,
)

data class AladhanHijriMonth(
    val en: String,
    val ar: String,
)

data class AladhanHijriWeekday(
    val en: String,
    val ar: String,
)

data class AsmaResponse(val data: List<AsmaDto>)
data class AsmaDto(
    val name: String, // Arabic
    val transliteration: String,
    val en: AsmaMeaning,
)
data class AsmaMeaning(val meaning: String)

/** Map an Aladhan day to the app's [PrayerDay] model. */
fun AladhanDayData.toPrayerDay(): PrayerDay {
    val parts = date.gregorian.date.split("-").map { it.toInt() }
    return PrayerDay(
        date = LocalDate.of(parts[2], parts[1], parts[0]),
        fajr = timings.fajr.substringBefore(" "),
        sunrise = timings.sunrise.substringBefore(" "),
        dhuhr = timings.dhuhr.substringBefore(" "),
        asr = timings.asr.substringBefore(" "),
        maghrib = timings.maghrib.substringBefore(" "),
        isha = timings.isha.substringBefore(" "),
        hijriDay = date.hijri.day.toInt(),
        hijriMonthEn = date.hijri.month.en,
        hijriMonthAr = date.hijri.month.ar,
        hijriYear = date.hijri.year.toInt(),
        hijriWeekdayEn = date.hijri.weekday.en,
        hijriWeekdayAr = date.hijri.weekday.ar,
    )
}

fun createAladhanService(): AladhanService {
    // Generous timeouts: on a slow connection the month calendar is a
    // 40 KB response and the timetable/Hijri screens used to sit on
    // "loading" until OkHttp's 10 s default cut the call off.
    val client = okhttp3.OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    val retrofit = Retrofit.Builder()
        .baseUrl("https://api.aladhan.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    return retrofit.create(AladhanService::class.java)
}
