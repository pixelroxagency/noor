package io.pixelrox.noor.data

import io.pixelrox.noor.data.model.PrayerDay
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * On-device prayer-time calculator (standard solar-position algorithm —
 * the same maths Aladhan uses, with the same per-method Fajr/Isha angles
 * and the same Hanafi/Shafi'i Asr shadow factor).
 *
 * This is the OFFLINE source for the monthly timetable and the Hijri
 * calendar: the code is bundled in the APK at install time, so all 12
 * months of the current year load with no internet at all. When the
 * device is online, [PrayerRepository] still prefers Aladhan's own
 * numbers and saves them to disk — the calculator is only the fallback
 * for months that were never downloaded.
 *
 * Verified against live Aladhan data (Dhaka, method 1 Karachi, Hanafi):
 * Jan / Mar / Jun / Sep / Dec 2026 — every prayer within 1 minute.
 *
 * Hijri dates use the tabular (Kuwaiti) Islamic calendar. Aladhan's
 * Hijri dates are Umm al-Qura based and can differ from the tabular
 * calendar by 0–2 days, so the Hijri day shown from the calculator is
 * approximate; cached/downloaded Aladhan months always show Aladhan's
 * own Hijri dates instead.
 */
object PrayerCalculator {

    /** Fajr angle, Isha angle (null = Isha is minutes after Maghrib). */
    private data class MethodParams(
        val fajrAngle: Double,
        val ishaAngle: Double?,
        val ishaMinutesAfterMaghrib: Int?,
    )

    private fun methodParams(method: Int): MethodParams = when (method) {
        1 -> MethodParams(18.0, 18.0, null) // Karachi
        2 -> MethodParams(15.0, 15.0, null) // ISNA
        3 -> MethodParams(18.0, 17.0, null) // Muslim World League
        4 -> MethodParams(18.5, null, 90) // Umm al-Qura
        5 -> MethodParams(19.5, 17.5, null) // Egypt
        7 -> MethodParams(17.7, 14.0, null) // University of Tehran
        8 -> MethodParams(19.5, null, 90) // Gulf Region
        9 -> MethodParams(18.0, 17.5, null) // Kuwait
        10 -> MethodParams(18.0, null, 90) // Qatar
        11 -> MethodParams(20.0, 18.0, null) // Singapore
        13 -> MethodParams(18.0, 17.0, null) // Diyanet
        15 -> MethodParams(18.0, 18.0, null) // Moonsighting Committee
        16 -> MethodParams(18.2, 18.2, null) // Dubai
        17 -> MethodParams(20.0, 18.0, null) // Malaysia
        20 -> MethodParams(20.0, 18.0, null) // Indonesia
        21 -> MethodParams(19.0, 17.0, null) // Morocco
        else -> MethodParams(18.0, 18.0, null) // default: Karachi
    }

    fun computeMonth(
        year: Int,
        month: Int,
        latitude: Double,
        longitude: Double,
        method: Int,
        school: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<PrayerDay> {
        val length = LocalDate.of(year, month, 1).lengthOfMonth()
        return (1..length).map { day ->
            computeDay(LocalDate.of(year, month, day), latitude, longitude, method, school, zone)
        }
    }

    fun computeDay(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        method: Int,
        school: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PrayerDay {
        val params = methodParams(method)
        val asrFactor = if (school == 1) 2.0 else 1.0 // Hanafi = 2, Shafi'i/Ahl-e-Hadith = 1
        val tzHours = zone.rules.getOffset(date.atStartOfDay()).totalSeconds / 3600.0

        val jd = julianDay(date.year, date.monthValue, date.dayOfMonth)
        val (decl, eqt) = sunPosition(jd)
        val noon = 12.0 + tzHours - longitude / 15.0 - eqt // Dhuhr (solar noon)

        val fajr = timeForAngle(latitude, decl, -params.fajrAngle, noon, -1.0)
        val sunrise = timeForAngle(latitude, decl, -0.833, noon, -1.0)
        val asrAngle = Math.toDegrees(
            atan(1.0 / (asrFactor + tan(Math.toRadians(kotlin.math.abs(latitude - decl))))),
        )
        val asr = timeForAngle(latitude, decl, asrAngle, noon, 1.0)
        val maghrib = timeForAngle(latitude, decl, -0.833, noon, 1.0)
        val isha = params.ishaAngle?.let { timeForAngle(latitude, decl, -it, noon, 1.0) }
            ?: (maghrib + (params.ishaMinutesAfterMaghrib ?: 90) / 60.0)

        val (hijriDay, hijriMonth, hijriYear) = gregorianToHijri(date)
        return PrayerDay(
            date = date,
            fajr = formatTime(fajr),
            sunrise = formatTime(sunrise),
            dhuhr = formatTime(noon),
            asr = formatTime(asr),
            maghrib = formatTime(maghrib),
            isha = formatTime(isha),
            hijriDay = hijriDay,
            hijriMonthEn = HIJRI_MONTHS_EN[hijriMonth - 1],
            hijriMonthAr = HIJRI_MONTHS_AR[hijriMonth - 1],
            hijriYear = hijriYear,
            hijriWeekdayEn = HIJRI_WEEKDAYS_EN[date.dayOfWeek.value % 7],
            hijriWeekdayAr = HIJRI_WEEKDAYS_AR[date.dayOfWeek.value % 7],
        )
    }

    private fun formatTime(hours: Double): String {
        val totalMinutes = Math.round(((hours % 24.0) + 24.0) % 24.0 * 60.0).toInt()
        return "%02d:%02d".format(totalMinutes / 60, totalMinutes % 60)
    }

    private fun timeForAngle(
        latitude: Double,
        declination: Double,
        angleDeg: Double,
        noon: Double,
        direction: Double,
    ): Double {
        val a = Math.toRadians(angleDeg)
        val lat = Math.toRadians(latitude)
        val dec = Math.toRadians(declination)
        var cosT = (sin(a) - sin(lat) * sin(dec)) / (cos(lat) * cos(dec))
        cosT = cosT.coerceIn(-1.0, 1.0)
        return noon + direction * (Math.toDegrees(acos(cosT)) / 15.0)
    }

    /** Returns (declination in degrees, equation of time in hours). */
    private fun sunPosition(julianDay: Double): Pair<Double, Double> {
        val d = julianDay - 2451545.0
        val g = Math.toRadians(357.529 + 0.98560028 * d)
        val q = Math.toRadians(280.459 + 0.98564736 * d)
        val l = q + Math.toRadians(1.915) * sin(g) + Math.toRadians(0.020) * sin(2.0 * g)
        val e = Math.toRadians(23.439 - 0.00000036 * d)
        var ra = Math.toDegrees(atan2(cos(e) * sin(l), cos(l))) / 15.0
        ra = (ra + 24.0) % 24.0
        val decl = Math.toDegrees(asin(sin(e) * sin(l)))
        val eqt = Math.toDegrees(q) / 15.0 - ra
        return decl to eqt
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** Tabular (Kuwaiti) Islamic calendar: returns (day, month, year). */
    private fun gregorianToHijri(date: LocalDate): Triple<Int, Int, Int> {
        var y = date.year
        var m = date.monthValue
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        var jd = floor(365.25 * (y + 4716)).toInt() +
            floor(30.6001 * (m + 1)).toInt() + date.dayOfMonth + b - 1524
        var l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l) / 709
        val day = l - (709 * month) / 24
        val year = 30 * n + j - 30
        return Triple(day, month, year)
    }

    // Month/weekday names match Aladhan's own spellings so cached and
    // calculated months look identical in the UI.
    private val HIJRI_MONTHS_EN = listOf(
        "Muḥarram", "Ṣafar", "Rabīʿ al-awwal", "Rabīʿ al-thānī",
        "Jumādá al-ūlá", "Jumādá al-ākhirah", "Rajab", "Shaʿbān",
        "Ramaḍān", "Shawwāl", "Dhū al-Qaʿdah", "Dhū al-Ḥijjah",
    )
    private val HIJRI_MONTHS_AR = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى",
        "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )
    // Index 0 = Sunday (dayOfWeek.value % 7: Sunday = 7 % 7 = 0).
    private val HIJRI_WEEKDAYS_EN = listOf(
        "al-Aḥad", "al-Ithnayn", "al-Thulāthāʾ", "al-Arbaʿāʾ",
        "al-Khamīs", "al-Jumuʿah", "al-Sabt",
    )
    private val HIJRI_WEEKDAYS_AR = listOf(
        "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت",
    )
}
