package io.pixelrox.noor.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.pixelrox.noor.data.api.createQuranService
import io.pixelrox.noor.data.api.mergeSurahEditions
import io.pixelrox.noor.data.model.Ayah
import io.pixelrox.noor.data.model.OfflineItem
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private val Context.downloadsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "noor_downloads",
)

/**
 * Optional offline downloads. NOTHING is downloaded automatically — every
 * method here is only called from a user tap (reader download buttons, or
 * the Library screen). Downloads live in the app's private filesDir:
 *
 * - Surah text (Arabic + Bengali JSON): filesDir/offline/surah_{n}.json
 * - Surah audio (one MP3 per ayah):    filesDir/offline_audio/{surah}_{ayah}.mp3
 *   plus a marker file audio_{surah}.json recording the expected ayah count.
 *
 * The registry (id -> OfflineItem) is a JSON string in the "noor_downloads"
 * DataStore. Other features (e.g. Hadith) can register their own items via
 * [registerItem]; [deleteItem] only deletes files this repository owns.
 */
class DownloadRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.downloadsDataStore
    private val gson = Gson()
    private val httpClient = OkHttpClient.Builder().build()

    private object Keys {
        val ITEMS_JSON = stringPreferencesKey("items_json")
    }

    private fun offlineDir(): File = File(appContext.filesDir, "offline").apply { mkdirs() }
    private fun audioDir(): File = File(appContext.filesDir, "offline_audio").apply { mkdirs() }

    fun offlineSurahFile(number: Int): File = File(offlineDir(), "surah_$number.json")
    fun offlineAudioFile(surah: Int, ayah: Int): File =
        File(audioDir(), "${surah}_$ayah.mp3")

    /** Uri of a downloaded ayah MP3, or null when it is not downloaded. */
    fun localAudioUri(surah: Int, ayah: Int): Uri? {
        val file = offlineAudioFile(surah, ayah)
        return if (file.exists() && file.length() > 0) Uri.fromFile(file) else null
    }

    // ------------------------------------------------------------ registry

    private suspend fun readItemsOnce(): MutableList<OfflineItem> {
        val json = kotlinx.coroutines.flow.first(dataStore.data)[Keys.ITEMS_JSON] ?: return mutableListOf()
        return runCatching {
            val type = object : TypeToken<List<OfflineItem>>() {}.type
            gson.fromJson<List<OfflineItem>>(json, type)?.toMutableList() ?: mutableListOf()
        }.getOrDefault(mutableListOf())
    }

    private suspend fun writeItems(items: List<OfflineItem>) {
        dataStore.edit { prefs -> prefs[Keys.ITEMS_JSON] = gson.toJson(items) }
    }

    /** Register (or replace) an item — also used by other features (Hadith). */
    suspend fun registerItem(item: OfflineItem) {
        val items = readItemsOnce()
        items.removeAll { it.id == item.id }
        items.add(item)
        writeItems(items)
    }

    fun offlineItems(): Flow<List<OfflineItem>> =
        dataStore.data.map { prefs ->
            val json = prefs[Keys.ITEMS_JSON] ?: return@map emptyList()
            runCatching {
                val type = object : TypeToken<List<OfflineItem>>() {}.type
                gson.fromJson<List<OfflineItem>>(json, type).orEmpty()
            }.getOrDefault(emptyList())
        }

    // ------------------------------------------------------- surah text

    /**
     * Downloads one surah's Arabic + Bengali text and stores it as JSON.
     * Called only from the reader's "Download for offline" button.
     */
    suspend fun downloadSurah(number: Int): OfflineItem = withContext(Dispatchers.IO) {
        val service = createQuranService()
        val editions = service.getSurahWithBengali(number)
        val audio = runCatching { service.getSurahAudio(number) }.getOrNull()
        val ayahs = mergeSurahEditions(editions.data, audio?.data)
        val file = offlineSurahFile(number)
        file.writeText(gson.toJson(ayahs))
        val name = runCatching {
            service.getSurahList().data.firstOrNull { it.number == number }?.englishName
        }.getOrNull() ?: "Surah $number"
        val item = OfflineItem(
            id = "surah:$number",
            kind = "surah",
            title = name,
            sizeBytes = file.length(),
            downloadedAtMillis = System.currentTimeMillis(),
        )
        registerItem(item)
        item
    }

    /** Offline ayahs for a surah, or null when it was never downloaded. */
    suspend fun getOfflineSurah(number: Int): List<Ayah>? = withContext(Dispatchers.IO) {
        val file = offlineSurahFile(number)
        if (!file.exists()) return@withContext null
        runCatching {
            val type = object : TypeToken<List<Ayah>>() {}.type
            gson.fromJson<List<Ayah>>(file.readText(), type)
        }.getOrNull()
    }

    suspend fun hasOfflineSurah(number: Int): Boolean = withContext(Dispatchers.IO) {
        val file = offlineSurahFile(number)
        file.exists() && file.length() > 0
    }

    // ------------------------------------------------------------ audio

    /**
     * Downloads every ayah MP3 of a surah (Mishary Rashid Alafasy, 128kbps)
     * into filesDir/offline_audio. [onProgress] is invoked on the calling
     * thread with (downloaded, total) after each ayah — callers should post
     * it to the main thread before touching Compose state. Already-downloaded
     * ayahs are skipped, so a failed run can resume. Called only from the
     * reader's "Download audio" button.
     */
    suspend fun downloadSurahAudio(
        number: Int,
        onProgress: (downloaded: Int, total: Int) -> Unit,
    ): OfflineItem = withContext(Dispatchers.IO) {
        val service = createQuranService()
        val audio = service.getSurahAudio(number)
        val ayahs = audio.data.ayahs
        var totalBytes = 0L
        var done = 0
        for (ayah in ayahs) {
            val file = offlineAudioFile(number, ayah.numberInSurah)
            if (!file.exists() || file.length() == 0L) {
                val request = Request.Builder().url(ayah.audio).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException(
                            "Audio download failed (HTTP ${response.code}) " +
                                "for Surah $number ayah ${ayah.numberInSurah}",
                        )
                    }
                    response.body?.byteStream()?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    } ?: throw IOException("Empty audio response for ayah ${ayah.numberInSurah}")
                }
            }
            totalBytes += file.length()
            done++
            onProgress(done, ayahs.size)
        }
        // Marker recording the expected ayah count, so hasOfflineAudio can
        // tell a complete download from a partial one.
        File(audioDir(), "audio_$number.json").writeText(
            gson.toJson(mapOf("surah" to number, "total" to ayahs.size)),
        )
        val name = runCatching {
            service.getSurahList().data.firstOrNull { it.number == number }?.englishName
        }.getOrNull() ?: "Surah $number"
        val item = OfflineItem(
            id = "audio:$number",
            kind = "audio",
            title = "$name — audio",
            sizeBytes = totalBytes,
            downloadedAtMillis = System.currentTimeMillis(),
        )
        registerItem(item)
        item
    }

    suspend fun hasOfflineAudio(number: Int): Boolean = withContext(Dispatchers.IO) {
        val marker = File(audioDir(), "audio_$number.json")
        if (!marker.exists()) return@withContext false
        val total = runCatching {
            gson.fromJson(marker.readText(), Map::class.java)["total"]
                .toString().toDouble().toInt()
        }.getOrNull() ?: return@withContext false
        val present = audioDir().listFiles()
            ?.count { it.name.startsWith("${number}_") && it.name.endsWith(".mp3") && it.length() > 0 }
            ?: 0
        present >= total
    }

    /**
     * Copies the downloaded MP3s of a surah into the phone's public
     * Downloads/Noor folder (MediaStore on API 29+, public Downloads dir
     * below that), so the user can also play them outside the app.
     * Returns how many files were copied.
     */
    suspend fun copyAudioToPublicDownloads(number: Int): Int = withContext(Dispatchers.IO) {
        val files = audioDir().listFiles()
            ?.filter { it.name.startsWith("${number}_") && it.name.endsWith(".mp3") }
            .orEmpty()
        var copied = 0
        for (file in files) {
            val displayName = "Noor - Surah ${number} - ${file.nameWithoutExtension}.mp3"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/Noor")
                }
                val uri = appContext.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values,
                ) ?: continue
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
                copied++
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Noor",
                ).apply { mkdirs() }
                file.copyTo(File(dir, displayName), overwrite = true)
                copied++
            }
        }
        copied
    }

    // ------------------------------------------------------------ delete

    suspend fun deleteItem(id: String) {
        withContext(Dispatchers.IO) {
            when {
                id.startsWith("surah:") -> {
                    id.removePrefix("surah:").toIntOrNull()?.let { n ->
                        offlineSurahFile(n).delete()
                    }
                }
                id.startsWith("audio:") -> {
                    id.removePrefix("audio:").toIntOrNull()?.let { n ->
                        File(audioDir(), "audio_$n.json").delete()
                        audioDir().listFiles()
                            ?.filter { it.name.startsWith("${n}_") && it.name.endsWith(".mp3") }
                            ?.forEach { it.delete() }
                    }
                }
                // Other kinds (e.g. hadith) own their files elsewhere; only
                // the registry entry is removed here.
            }
        }
        val items = readItemsOnce()
        items.removeAll { it.id == id }
        writeItems(items)
    }
}
