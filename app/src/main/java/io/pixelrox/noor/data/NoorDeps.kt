package io.pixelrox.noor.data

import android.content.Context
import io.pixelrox.noor.data.api.AladhanService
import io.pixelrox.noor.data.api.GeminiService
import io.pixelrox.noor.data.api.HadithService
import io.pixelrox.noor.data.api.OverpassService
import io.pixelrox.noor.data.api.QuranService
import io.pixelrox.noor.data.api.TafsirService
import io.pixelrox.noor.data.api.WordByWordService
import io.pixelrox.noor.data.api.createAladhanService
import io.pixelrox.noor.data.api.createHadithService
import io.pixelrox.noor.data.api.createOverpassMirrorService
import io.pixelrox.noor.data.api.createOverpassService
import io.pixelrox.noor.data.api.createQuranService
import io.pixelrox.noor.data.api.createTafsirService
import io.pixelrox.noor.data.api.createWordByWordService
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Simple service locator (no DI framework) holding the shared singletons:
 * Retrofit services, DataStore settings, and repositories.
 * Feature ViewModels access these via `NoorDeps.*`.
 */
object NoorDeps {
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val context: Context get() = appContext

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }

    val aladhan: AladhanService by lazy { createAladhanService() }
    val quran: QuranService by lazy { createQuranService() }
    val tafsir: TafsirService by lazy { createTafsirService() }
    val wordByWord: WordByWordService by lazy { createWordByWordService() }
    val hadith: HadithService by lazy { createHadithService() }
    val overpass: OverpassService by lazy { createOverpassService() }
    val overpassMirror: OverpassService by lazy { createOverpassMirrorService() }

    val gemini: GeminiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GeminiService::class.java)
    }

    val prayerRepository: PrayerRepository by lazy {
        PrayerRepository(aladhan, settingsRepository, appContext.filesDir)
    }
    val quranRepository: QuranRepository by lazy {
        QuranRepository(quran, tafsir, wordByWord, appContext)
    }
    val hadithRepository: HadithRepository by lazy {
        HadithRepository(hadith, appContext)
    }
    val duaRepository: DuaRepository by lazy { DuaRepository(appContext) }
    val trackerRepository: TrackerRepository by lazy {
        TrackerRepository(appContext)
    }
    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(appContext)
    }
    val zakatRepository: ZakatRepository by lazy { ZakatRepository(appContext) }
    val tasbihRepository: TasbihRepository by lazy { TasbihRepository(appContext) }
}
