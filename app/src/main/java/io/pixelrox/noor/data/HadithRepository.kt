package io.pixelrox.noor.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.pixelrox.noor.data.api.HadithService
import io.pixelrox.noor.data.model.HADITH_BOOKS
import io.pixelrox.noor.data.model.Hadith
import io.pixelrox.noor.data.model.OfflineItem
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * Hadith repository: fetches from the fawazahmed0 hadith-api dataset via the
 * jsDelivr CDN (see HadithApi.kt) and keeps optional per-page offline copies
 * under filesDir/offline/.
 *
 * Offline registration uses the ONE shared registry in [DownloadRepository]
 * ("noor_downloads" DataStore, single JSON list under key "items_json") so
 * downloaded hadith pages appear in the Library downloads list alongside
 * surahs and audio. Do not add a second registry here.
 *
 * A few hadiths (e.g. Nawawi #10) have no Bengali translation in this
 * dataset — those return the English translation instead and the UI labels
 * it as an English fallback, exactly like the web app.
 */
class HadithRepository(
    private val hadith: HadithService,
    context: Context,
) {
    private val appContext = context.applicationContext
    private val gson = Gson()
    private val downloads = DownloadRepository(appContext)
    private val offlineDir: File get() = File(appContext.filesDir, "offline").apply { mkdirs() }

    /** Fetch one hadith: Arabic + Bengali + English in parallel. */
    suspend fun getHadith(bookSlug: String, number: Int): Hadith = coroutineScope {
        val arabicDeferred = async { runCatching { hadith.getArabic(bookSlug, number) }.getOrNull() }
        val bengaliDeferred = async { runCatching { hadith.getBengali(bookSlug, number) }.getOrNull() }
        val englishDeferred = async { runCatching { hadith.getEnglish(bookSlug, number) }.getOrNull() }

        val arabic = arabicDeferred.await()?.text
            ?: throw IllegalStateException("Arabic text missing for $bookSlug #$number")
        val bengali = bengaliDeferred.await()?.text?.takeIf { it.isNotBlank() }
        val english = englishDeferred.await()?.text?.takeIf { it.isNotBlank() }
        Hadith(
            number = number,
            arabic = arabic,
            bengali = bengali,
            english = english,
            bookSlug = bookSlug,
        )
    }

    /** Fetch one page (10 hadiths by default), in number order. */
    suspend fun getPage(bookSlug: String, page: Int, pageSize: Int = 10): List<Hadith> {
        val total = HADITH_BOOKS.firstOrNull { it.slug == bookSlug }?.totalHadiths
            ?: return emptyList()
        val firstNumber = (page - 1) * pageSize + 1
        if (firstNumber > total) return emptyList()
        val lastNumber = minOf(firstNumber + pageSize - 1, total)
        return coroutineScope {
            (firstNumber..lastNumber).map { number ->
                async { runCatching { getHadith(bookSlug, number) }.getOrNull() }
            }.awaitAll().filterNotNull().sortedBy { it.number }
        }
    }

    /** Download a page's hadiths as JSON into filesDir/offline/ and register it. */
    suspend fun downloadPage(bookSlug: String, page: Int) {
        val items = getPage(bookSlug, page)
        val file = offlineFile(bookSlug, page)
        file.writeText(gson.toJson(items))
        val book = HADITH_BOOKS.firstOrNull { it.slug == bookSlug }
        val item = OfflineItem(
            id = "hadith:$bookSlug:$page",
            kind = "hadith",
            title = "${book?.nameEnglish ?: bookSlug} — Page $page",
            sizeBytes = file.length(),
            downloadedAtMillis = System.currentTimeMillis(),
        )
        downloads.registerItem(item)
    }

    /** Offline copy of a page, or null when it was never downloaded. */
    suspend fun getOfflinePage(bookSlug: String, page: Int): List<Hadith>? {
        val file = offlineFile(bookSlug, page)
        if (!file.exists()) return null
        return runCatching {
            val type = object : TypeToken<List<Hadith>>() {}.type
            gson.fromJson<List<Hadith>>(file.readText(), type)
        }.getOrNull()
    }

    /** True when this page has an offline copy on the device. */
    suspend fun isPageDownloaded(bookSlug: String, page: Int): Boolean =
        offlineFile(bookSlug, page).exists()

    /** Remove a downloaded page (file + registry entry). */
    suspend fun removeDownloadedPage(bookSlug: String, page: Int) {
        offlineFile(bookSlug, page).delete()
        downloads.deleteItem("hadith:$bookSlug:$page")
    }

    /** All registered offline downloads (used by the Library screen). */
    fun downloadedItems(): Flow<List<OfflineItem>> = downloads.offlineItems()

    private fun offlineFile(bookSlug: String, page: Int): File =
        File(offlineDir, "hadith-$bookSlug-$page.json")
}
