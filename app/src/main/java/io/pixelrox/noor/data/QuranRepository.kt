package io.pixelrox.noor.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.pixelrox.noor.data.api.QuranService
import io.pixelrox.noor.data.api.TafsirService
import io.pixelrox.noor.data.api.WordByWordService
import io.pixelrox.noor.data.api.mergeSurahEditions
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.data.model.SurahInfo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val Context.quranDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_quran",
)

/**
 * Quran repository.
 *
 * Persistence:
 * - Bookmarks, memorised ayahs and khatm progress live in the "noor_quran"
 *   DataStore (small string sets, encoded "surah:ayah" / "surah").
 * - Ayah notes live in a JSON file (filesDir/quran_notes.json) because notes
 *   are free text and do not fit a small preference set well.
 * - Last-read is stored in this DataStore AND mirrored into
 *   [SettingsRepository] (lastReadSurah / lastReadAyah) so Home can show it.
 *
 * NOTE (skeleton quirk, 2026-12-03): SettingsRepository.settingsValue() and
 * update() collect the settings flow without first(), so they never return.
 * The mirror below is therefore attempted best-effort with a timeout and
 * never blocks reading; the noor_quran copy is the source of truth until
 * that is fixed upstream.
 */
class QuranRepository(
    private val quran: QuranService,
    private val tafsir: TafsirService,
    private val wordByWord: WordByWordService,
    context: Context,
) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.quranDataStore
    private val settingsRepository = SettingsRepository(appContext)

    /** Lazily created so this class never depends on the download feature's cycle. */
    private val downloads by lazy { DownloadRepository(appContext) }

    private val gson = Gson()

    private var surahListCache: List<SurahInfo>? = null
    private val surahCache = mutableMapOf<Int, List<Ayah>>()

    private object Keys {
        val BOOKMARKS = stringSetPreferencesKey("bookmarks")
        val MEMORISED = stringSetPreferencesKey("memorised")
        val KHATM_READ = stringSetPreferencesKey("khatm_read")
        val LAST_SURAH = intPreferencesKey("last_read_surah")
        val LAST_AYAH = intPreferencesKey("last_read_ayah")
        val NOTES_VERSION = intPreferencesKey("notes_version")
    }

    private fun encode(surah: Int, ayah: Int) = "$surah:$ayah"

    private fun decode(raw: String): Pair<Int, Int>? {
        val parts = raw.split(":")
        if (parts.size != 2) return null
        val s = parts[0].toIntOrNull() ?: return null
        val a = parts[1].toIntOrNull() ?: return null
        return s to a
    }

    // ---------------------------------------------------------------- list

    /** All 114 surahs (cached in memory after the first fetch). */
    suspend fun getSurahList(): List<SurahInfo> {
        surahListCache?.let { return it }
        val list = quran.getSurahList().data.map { dto ->
            SurahInfo(
                number = dto.number,
                nameArabic = dto.name,
                nameEnglish = dto.englishName,
                nameEnglishTranslation = dto.englishNameTranslation,
                revelationType = dto.revelationType,
                ayahCount = dto.numberOfAyahs,
            )
        }
        surahListCache = list
        return list
    }

    suspend fun getSurahInfo(number: Int): SurahInfo? =
        getSurahList().firstOrNull { it.number == number }

    // -------------------------------------------------------------- reading

    /**
     * Arabic (Uthmani) + Bengali ayahs for a surah, with Alafasy audio URLs.
     * Prefers an offline copy downloaded via [DownloadRepository] when one
     * exists; otherwise fetches from AlQuran Cloud.
     */
    suspend fun getSurah(number: Int): List<Ayah> {
        downloads.getOfflineSurah(number)?.let { return it }
        surahCache[number]?.let { return it }
        val editions = quran.getSurahWithBengali(number)
        val audio = runCatching { quran.getSurahAudio(number) }.getOrNull()
        val ayahs = mergeSurahEditions(editions.data, audio?.data)
        surahCache[number] = ayahs
        return ayahs
    }

    /**
     * Tafsir for one ayah. Tries Bengali Fathul Majid (Quran.com tafsir 381)
     * first, falls back to English Ibn Kathir abridged (169). Returns null
     * when neither is available. HTML from the API is stripped to plain text.
     * The [String] result does not carry its source; callers that need the
     * label should use [getTafsirWithSource].
     */
    suspend fun getTafsir(surah: Int, ayah: Int): String? =
        getTafsirWithSource(surah, ayah)?.text

    /** Like [getTafsir] but also reports which source was used. */
    suspend fun getTafsirWithSource(surah: Int, ayah: Int): TafsirResult? {
        val key = "$surah:$ayah"
        val bengali = runCatching { tafsir.getTafsir(381, key).tafsir?.text }
            .getOrNull()?.let(::stripHtml)?.takeIf { it.isNotBlank() }
        if (bengali != null) return TafsirResult(bengali, TafsirSource.BENGALI)
        val english = runCatching { tafsir.getTafsir(169, key).tafsir?.text }
            .getOrNull()?.let(::stripHtml)?.takeIf { it.isNotBlank() }
        if (english != null) return TafsirResult(english, TafsirSource.ENGLISH)
        return null
    }

    enum class TafsirSource { BENGALI, ENGLISH }
    data class TafsirResult(val text: String, val source: TafsirSource)

    private fun stripHtml(html: String): String =
        html.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Word-by-word verses for a surah (Quran.com v4, Bengali translation 20). */
    suspend fun getWordByWord(surah: Int): List<io.pixelrox.noor.data.api.VerseDto> =
        wordByWord.getVerses(surah).verses

    // ----------------------------------------------------------- bookmarks

    suspend fun toggleBookmark(surah: Int, ayah: Int) {
        val key = encode(surah, ayah)
        dataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS].orEmpty().toMutableSet()
            if (!current.remove(key)) current.add(key)
            prefs[Keys.BOOKMARKS] = current
        }
    }

    fun bookmarkedAyahs(): Flow<Set<Pair<Int, Int>>> =
        dataStore.data.map { prefs ->
            prefs[Keys.BOOKMARKS].orEmpty().mapNotNull(::decode).toSet()
        }

    // -------------------------------------------------------------- notes

    private fun notesFile(): File = File(appContext.filesDir, "quran_notes.json")

    private suspend fun readNotes(): MutableMap<String, String> =
        withContext(Dispatchers.IO) {
            val file = notesFile()
            if (!file.exists()) return@withContext mutableMapOf()
            runCatching {
                val type = object : TypeToken<Map<String, String>>() {}.type
                gson.fromJson<Map<String, String>>(file.readText(), type)
                    ?.toMutableMap() ?: mutableMapOf()
            }.getOrDefault(mutableMapOf())
        }

    private suspend fun writeNotes(notes: Map<String, String>) =
        withContext(Dispatchers.IO) {
            notesFile().writeText(gson.toJson(notes))
        }

    suspend fun saveNote(surah: Int, ayah: Int, note: String) {
        val notes = readNotes()
        if (note.isBlank()) notes.remove(encode(surah, ayah))
        else notes[encode(surah, ayah)] = note.trim()
        writeNotes(notes)
        // Bump a DataStore counter so notes() re-emits after every save.
        dataStore.edit { prefs ->
            prefs[Keys.NOTES_VERSION] = (prefs[Keys.NOTES_VERSION] ?: 0) + 1
        }
    }

    suspend fun getNote(surah: Int, ayah: Int): String? =
        readNotes()[encode(surah, ayah)]

    suspend fun deleteNote(surah: Int, ayah: Int) = saveNote(surah, ayah, "")

    /** All notes, keyed by (surah, ayah). Read fresh from the JSON file. */
    fun notes(): Flow<Map<Pair<Int, Int>, String>> =
        dataStore.data.map { readNotes().mapNotNull { (k, v) -> decode(k)?.to(v) }.toMap() }

    // ----------------------------------------------------------- last read

    /**
     * Saves the last-read position. The noor_quran copy is authoritative;
     * the SettingsRepository mirror is best-effort (see class doc).
     */
    suspend fun saveLastRead(surah: Int, ayah: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SURAH] = surah
            prefs[Keys.LAST_AYAH] = ayah
        }
        withTimeoutOrNull(2_000) {
            runCatching {
                settingsRepository.update { it.copy(lastReadSurah = surah, lastReadAyah = ayah) }
            }
        }
    }

    suspend fun getLastRead(): Pair<Int, Int> {
        val prefs = dataStore.data.first()
        val surah = prefs[Keys.LAST_SURAH] ?: 1
        val ayah = prefs[Keys.LAST_AYAH] ?: 1
        return surah to ayah
    }

    // -------------------------------------------------------------- khatm

    /** Marks one surah read (114 surahs = one khatm). */
    suspend fun markSurahRead(number: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.KHATM_READ] = prefs[Keys.KHATM_READ].orEmpty() + number.toString()
        }
    }

    /** Toggles a surah's read tick (used by the khatm list). */
    suspend fun toggleSurahRead(number: Int) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.KHATM_READ].orEmpty().toMutableSet()
            if (!current.remove(number.toString())) current.add(number.toString())
            prefs[Keys.KHATM_READ] = current
        }
    }

    /** Clears all khatm ticks to start a new khatm. */
    suspend fun resetKhatm() {
        dataStore.edit { prefs -> prefs[Keys.KHATM_READ] = emptySet() }
    }

    fun khatmProgress(): Flow<Set<Int>> =
        dataStore.data.map { prefs ->
            prefs[Keys.KHATM_READ].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        }

    // --------------------------------------------------------------- hifz

    suspend fun markMemorised(surah: Int, ayah: Int, memorised: Boolean) {
        val key = encode(surah, ayah)
        dataStore.edit { prefs ->
            val current = prefs[Keys.MEMORISED].orEmpty().toMutableSet()
            if (memorised) current.add(key) else current.remove(key)
            prefs[Keys.MEMORISED] = current
        }
    }

    fun memorisedAyahs(): Flow<Set<Pair<Int, Int>>> =
        dataStore.data.map { prefs ->
            prefs[Keys.MEMORISED].orEmpty().mapNotNull(::decode).toSet()
        }
}
