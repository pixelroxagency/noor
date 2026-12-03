package io.pixelrox.noor.data.model

import java.time.LocalDate

/** One day of prayer times, from the Aladhan API. Times are "HH:mm" (24h). */
data class PrayerDay(
    val date: LocalDate,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
    val hijriDay: Int,
    val hijriMonthEn: String,
    val hijriMonthAr: String,
    val hijriYear: Int,
    val hijriWeekdayEn: String,
    val hijriWeekdayAr: String,
)

enum class Prayer {
    FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA;

    val key: String
        get() = name.lowercase()
}

/** A forbidden (makruh) prayer window, labelled approximate in the UI. */
data class ForbiddenWindow(
    val labelKey: String, // string resource key: sunrise / zenith / sunset
    val startMinutes: Int, // minutes from midnight
    val endMinutes: Int,
)

/** One surah in the list (AlQuran Cloud). */
data class SurahInfo(
    val number: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val nameEnglishTranslation: String,
    val revelationType: String, // Meccan / Medinan
    val ayahCount: Int,
)

/** One ayah with Arabic (Uthmani) text + Bengali translation. */
data class Ayah(
    val number: Int, // number within the surah
    val numberInQuran: Int, // global ayah number (for audio URLs)
    val arabic: String,
    val bengali: String,
    val audioUrl: String?,
)

/** One hadith book. Totals verified from the web app. */
data class HadithBook(
    val slug: String, // bukhari, muslim, abudawud, tirmidhi, nasai, ibnmajah, malik, nawawi
    val nameEnglish: String,
    val nameArabic: String,
    val totalHadiths: Int,
)

val HADITH_BOOKS = listOf(
    HadithBook("bukhari", "Sahih al-Bukhari", "صحيح البخاري", 7563),
    HadithBook("muslim", "Sahih Muslim", "صحيح مسلم", 7563),
    HadithBook("abudawud", "Sunan Abu Dawud", "سنن أبي داود", 5274),
    HadithBook("tirmidhi", "Jami at-Tirmidhi", "جامع الترمذي", 3956),
    HadithBook("nasai", "Sunan an-Nasa'i", "سنن النسائي", 5758),
    HadithBook("ibnmajah", "Sunan Ibn Majah", "سنن ابن ماجه", 4341),
    HadithBook("malik", "Muwatta Malik", "موطأ مالك", 1858),
    HadithBook("nawawi", "Nawawi's Forty", "الأربعون النووية", 42),
)

/** One hadith (Arabic + Bengali; English fallback where Bengali is missing). */
data class Hadith(
    val number: Int,
    val arabic: String,
    val bengali: String?,
    val english: String?,
    val bookSlug: String,
) {
    /** Bengali if present, otherwise English (labelled as fallback in the UI). */
    val displayTranslation: String get() = bengali ?: english.orEmpty()
    val isEnglishFallback: Boolean get() = bengali.isNullOrBlank()
}

/** One dua / adhkar entry. Titles + meanings are localised in 14 languages. */
data class Dua(
    val id: String,
    val category: String, // morning / evening / quran / daily
    val arabic: String,
    val transliterationBn: String, // Bengali-script pronunciation aid (stays Bengali)
    val source: String, // e.g. "Surah Al-Furqan, Ayah 74"
    val repeatCount: Int,
    val titles: Map<String, String>, // language code -> title
    val meanings: Map<String, String>, // language code -> meaning
) {
    fun title(lang: String): String = titles[lang] ?: titles["en"].orEmpty()
    fun meaning(lang: String): String = meanings[lang] ?: meanings["en"].orEmpty()
}

/** One of Allah's 99 Names. */
data class AsmaName(
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val meaningEn: String,
    val audioUrl: String?,
)

/** A nearby mosque (Overpass / OpenStreetMap). */
data class Mosque(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
)

/** A halal food place (Overpass / OpenStreetMap). */
data class HalalPlace(
    val name: String,
    val kind: String, // restaurant / shop / bakery ...
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
)

/** Prayer-tracker state for one day: 1 = prayed, 2 = qada (made up later), 0 = missed. */
data class DayPrayerStatus(
    val date: LocalDate,
    val fajr: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0,
) {
    val prayedCount: Int
        get() = listOf(fajr, dhuhr, asr, maghrib, isha).count { it == 1 }
    /** Prayed on time (1) or made up as qada (2) — both count as performed. */
    val performedCount: Int
        get() = listOf(fajr, dhuhr, asr, maghrib, isha).count { it == 1 || it == 2 }
    val isFullDay: Boolean get() = performedCount == 5
}

/** Zakat calculation record (history). */
data class ZakatRecord(
    val id: Long,
    val timestampMillis: Long,
    val cash: Double,
    val goldGrams: Double,
    val silverGrams: Double,
    val goldPricePerGram: Double,
    val silverPricePerGram: Double,
    val zakatDue: Double,
)

/** An offline-downloaded item (text or audio), listed in the Library. */
data class OfflineItem(
    val id: String, // e.g. "surah:2" / "hadith:bukhari:1" / "audio:2"
    val kind: String, // surah / hadith / audio
    val title: String,
    val sizeBytes: Long,
    val downloadedAtMillis: Long,
)

/** Supported UI languages (14), with flag emoji + country name. */
data class AppLanguage(
    val code: String, // bn, en, ar, hi, ur, id, tr, fa, ms, ha, uz, ps, so, fr
    val nativeName: String,
    val country: String,
    val flag: String,
    val rtl: Boolean = false,
)

val APP_LANGUAGES = listOf(
    AppLanguage("bn", "বাংলা", "Bangladesh", "🇧🇩"),
    AppLanguage("en", "English", "International", "🇬🇧"),
    AppLanguage("ar", "العربية", "Saudi Arabia", "🇸🇦", rtl = true),
    AppLanguage("hi", "हिन्दी", "India", "🇮🇳"),
    AppLanguage("ur", "اردو", "Pakistan", "🇵🇰", rtl = true),
    AppLanguage("id", "Bahasa Indonesia", "Indonesia", "🇮🇩"),
    AppLanguage("tr", "Türkçe", "Türkiye", "🇹🇷"),
    AppLanguage("fa", "فارسی", "Iran", "🇮🇷", rtl = true),
    AppLanguage("ms", "Bahasa Melayu", "Malaysia", "🇲🇾"),
    AppLanguage("ha", "Hausa", "Nigeria", "🇳🇬"),
    AppLanguage("uz", "O'zbekcha", "Uzbekistan", "🇺🇿"),
    AppLanguage("ps", "پښتو", "Afghanistan", "🇦🇫", rtl = true),
    AppLanguage("so", "Soomaali", "Somalia", "🇸🇴"),
    AppLanguage("fr", "Français", "Senegal", "🇸🇳"),
)
