package io.pixelrox.noor.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.pixelrox.noor.R
import io.pixelrox.noor.ui.assistant.AssistantScreen
import io.pixelrox.noor.ui.components.MiniAudioPlayer
import io.pixelrox.noor.ui.dua.DuaScreen
import io.pixelrox.noor.ui.hadith.HadithBooksScreen
import io.pixelrox.noor.ui.hadith.HadithReaderScreen
import io.pixelrox.noor.ui.home.HomeScreen
import io.pixelrox.noor.ui.home.NotificationsScreen
import io.pixelrox.noor.ui.library.DownloadsScreen
import io.pixelrox.noor.ui.library.LibraryScreen
import io.pixelrox.noor.ui.names.NamesScreen
import io.pixelrox.noor.ui.others.HajjScreen
import io.pixelrox.noor.ui.others.HalalFoodScreen
import io.pixelrox.noor.ui.others.HijriCalendarScreen
import io.pixelrox.noor.ui.others.LandmarksScreen
import io.pixelrox.noor.ui.others.LearnPrayerScreen
import io.pixelrox.noor.ui.others.MakkahLiveScreen
import io.pixelrox.noor.ui.others.MosquesScreen
import io.pixelrox.noor.ui.others.OthersScreen
import io.pixelrox.noor.ui.others.QiblaScreen
import io.pixelrox.noor.ui.others.RamadanScreen
import io.pixelrox.noor.ui.others.TimetableScreen
import io.pixelrox.noor.ui.others.ZakatScreen
import io.pixelrox.noor.ui.prayer.PrayerTrackerScreen
import io.pixelrox.noor.ui.prayer.QazaScreen
import io.pixelrox.noor.ui.prayer.WidgetPreviewScreen
import io.pixelrox.noor.ui.quran.BookmarksScreen
import io.pixelrox.noor.ui.quran.HifzScreen
import io.pixelrox.noor.ui.quran.KhatmScreen
import io.pixelrox.noor.ui.quran.QuranListScreen
import io.pixelrox.noor.ui.quran.QuranSearchScreen
import io.pixelrox.noor.ui.quran.SurahReaderScreen
import io.pixelrox.noor.ui.settings.AboutSettingsScreen
import io.pixelrox.noor.ui.settings.AiSettingsScreen
import io.pixelrox.noor.ui.settings.AppearanceSettingsScreen
import io.pixelrox.noor.ui.settings.LanguageSettingsScreen
import io.pixelrox.noor.ui.settings.LocationSettingsScreen
import io.pixelrox.noor.ui.settings.NotificationsSettingsScreen
import io.pixelrox.noor.ui.settings.PrayerSettingsScreen
import io.pixelrox.noor.ui.settings.ReadingSettingsScreen
import io.pixelrox.noor.ui.settings.SettingsScreen
import io.pixelrox.noor.ui.tasbih.TasbihScreen

/**
 * All navigation routes. The footer has EXACTLY four items (Home, Islamic
 * Library, Others, Settings) — mirroring the web app. Everything else is a
 * detail route reached from a hub or from Home.
 */
object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val OTHERS = "others"
    const val SETTINGS = "settings"
    const val SETTINGS_LANGUAGE = "settings/language"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_PRAYER = "settings/prayer"
    const val SETTINGS_NOTIFICATIONS = "settings/notifications"
    const val SETTINGS_READING = "settings/reading"
    const val SETTINGS_AI = "settings/ai"
    const val SETTINGS_ABOUT = "settings/about"
    const val LOCATION = "location"

    const val NOTIFICATIONS = "notifications"
    const val TIMETABLE = "timetable"
    const val QIBLA = "qibla"
    const val HIJRI = "hijri"
    const val TASBIH = "tasbih"
    const val QURAN = "quran"
    const val QURAN_SEARCH = "quran-search"
    const val SURAH = "surah/{surahNumber}?ayah={ayahNumber}"
    const val HIFZ = "hifz"
    const val BOOKMARKS = "bookmarks"
    const val KHATM = "khatm"
    const val HADITH = "hadith"
    const val HADITH_READER = "hadith/{bookSlug}/{page}"
    const val DUA = "dua"
    const val NAMES = "names"
    const val TRACKER = "tracker"
    const val QAZA = "qaza"
    const val ZAKAT = "zakat"
    const val MOSQUES = "mosques"
    const val HALAL = "halal"
    const val RAMADAN = "ramadan"
    const val HAJJ = "hajj"
    const val MAKKAH = "makkah"
    const val LANDMARKS = "landmarks"
    const val LEARN = "learn"
    const val ASSISTANT = "assistant"
    const val WIDGET = "widget"
    const val DOWNLOADS = "downloads"

    fun surah(number: Int, ayah: Int = 0) = "surah/$number?ayah=$ayah"
    fun hadithReader(bookSlug: String, page: Int) = "hadith/$bookSlug/$page"
}

private data class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

/**
 * Custom bottom bar — replaces Material3 NavigationBarItem.
 *
 * Why: "Islamic Library" / "ইসলামিক লাইব্রেরি" (and several other
 * languages: French, Hausa, …) is the only label that wraps to two lines.
 * NavigationBarItem centres each item's icon+label column inside the bar,
 * so that one item's icon sat higher than the other three and its text
 * baseline did not match. Here every item has the exact same fixed slots
 * — a 32dp icon pill and a 28dp label box (room for two lines) — so all
 * four icons sit on one line and all four labels start on one line,
 * whether the label is one line ("Home") or two ("Islamic Library").
 * The full approved label is kept; nothing is shortened or ellipsised.
 */
@Composable
private fun NoorBottomBar(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onItemClick: (String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                val label = stringResource(item.labelRes)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onItemClick(item.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = label,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Text(
                        text = label,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun NoorNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val bottomItems = listOf(
        BottomNavItem(Routes.HOME, R.string.nav_home, androidx.compose.material.icons.Icons.Filled.Home),
        BottomNavItem(Routes.LIBRARY, R.string.nav_library, androidx.compose.material.icons.Icons.Filled.MenuBook),
        BottomNavItem(Routes.OTHERS, R.string.nav_others, androidx.compose.material.icons.Icons.Filled.GridView),
        BottomNavItem(Routes.SETTINGS, R.string.nav_settings, androidx.compose.material.icons.Icons.Filled.Settings),
    )
    val bottomRoutes = bottomItems.map { it.route }.toSet()
    val showBottomBar = currentRoute in bottomRoutes

    Scaffold(
        bottomBar = {
            Column {
                // Persistent audio bar: visible on EVERY screen while Quran /
                // Hifz audio is playing or paused, so it can always be
                // paused or stopped — even after leaving the reader.
                MiniAudioPlayer(navController)
                if (showBottomBar) {
                    NoorBottomBar(
                        items = bottomItems,
                        currentRoute = currentRoute,
                        onItemClick = { route ->
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.HOME) { HomeScreen(navController) }
            composable(Routes.LIBRARY) { LibraryScreen(navController) }
            composable(Routes.OTHERS) { OthersScreen(navController) }
            composable(Routes.SETTINGS) { SettingsScreen(navController) }
            composable(Routes.SETTINGS_LANGUAGE) { LanguageSettingsScreen(navController) }
            composable(Routes.SETTINGS_APPEARANCE) { AppearanceSettingsScreen(navController) }
            composable(Routes.SETTINGS_PRAYER) { PrayerSettingsScreen(navController) }
            composable(Routes.SETTINGS_NOTIFICATIONS) { NotificationsSettingsScreen(navController) }
            composable(Routes.SETTINGS_READING) { ReadingSettingsScreen(navController) }
            composable(Routes.SETTINGS_AI) { AiSettingsScreen(navController) }
            composable(Routes.SETTINGS_ABOUT) { AboutSettingsScreen(navController) }
            composable(Routes.LOCATION) { LocationSettingsScreen(navController) }

            composable(Routes.NOTIFICATIONS) { NotificationsScreen(navController) }
            composable(Routes.TIMETABLE) { TimetableScreen(navController) }
            composable(Routes.QIBLA) { QiblaScreen(navController) }
            composable(Routes.HIJRI) { HijriCalendarScreen(navController) }
            composable(Routes.TASBIH) { TasbihScreen(navController) }
            composable(Routes.QURAN) { QuranListScreen(navController) }
            composable(Routes.QURAN_SEARCH) { QuranSearchScreen(navController) }
            composable(
                Routes.SURAH,
                arguments = listOf(
                    navArgument("surahNumber") { type = NavType.IntType },
                    navArgument("ayahNumber") { type = NavType.IntType; defaultValue = 0 },
                ),
            ) { entry ->
                SurahReaderScreen(
                    navController,
                    entry.arguments?.getInt("surahNumber") ?: 1,
                    entry.arguments?.getInt("ayahNumber") ?: 0,
                )
            }
            composable(Routes.HIFZ) { HifzScreen(navController) }
            composable(Routes.BOOKMARKS) { BookmarksScreen(navController) }
            composable(Routes.KHATM) { KhatmScreen(navController) }
            composable(Routes.HADITH) { HadithBooksScreen(navController) }
            composable(
                Routes.HADITH_READER,
                arguments = listOf(
                    navArgument("bookSlug") { type = NavType.StringType },
                    navArgument("page") { type = NavType.IntType },
                ),
            ) { entry ->
                HadithReaderScreen(
                    navController,
                    entry.arguments?.getString("bookSlug") ?: "bukhari",
                    entry.arguments?.getInt("page") ?: 1,
                )
            }
            composable(Routes.DUA) { DuaScreen(navController) }
            composable(Routes.NAMES) { NamesScreen(navController) }
            composable(Routes.TRACKER) { PrayerTrackerScreen(navController) }
            composable(Routes.QAZA) { QazaScreen(navController) }
            composable(Routes.ZAKAT) { ZakatScreen(navController) }
            composable(Routes.MOSQUES) { MosquesScreen(navController) }
            composable(Routes.HALAL) { HalalFoodScreen(navController) }
            composable(Routes.RAMADAN) { RamadanScreen(navController) }
            composable(Routes.HAJJ) { HajjScreen(navController) }
            composable(Routes.MAKKAH) { MakkahLiveScreen(navController) }
            composable(Routes.LANDMARKS) { LandmarksScreen(navController) }
            composable(Routes.LEARN) { LearnPrayerScreen(navController) }
            composable(Routes.ASSISTANT) { AssistantScreen(navController) }
            composable(Routes.WIDGET) { WidgetPreviewScreen(navController) }
            composable(Routes.DOWNLOADS) { DownloadsScreen(navController) }
        }
    }
}

fun NavController.navigateSingleTop(route: String) {
    navigate(route) { launchSingleTop = true }
}
