package io.pixelrox.noor.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import io.pixelrox.noor.ui.quran.SurahReaderScreen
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

    const val NOTIFICATIONS = "notifications"
    const val TIMETABLE = "timetable"
    const val QIBLA = "qibla"
    const val HIJRI = "hijri"
    const val TASBIH = "tasbih"
    const val QURAN = "quran"
    const val SURAH = "surah/{surahNumber}"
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
    const val LEARN = "learn"
    const val ASSISTANT = "assistant"
    const val WIDGET = "widget"
    const val DOWNLOADS = "downloads"

    fun surah(number: Int) = "surah/$number"
    fun hadithReader(bookSlug: String, page: Int) = "hadith/$bookSlug/$page"
}

private data class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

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
            if (showBottomBar) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.labelRes)) },
                        )
                    }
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

            composable(Routes.NOTIFICATIONS) { NotificationsScreen(navController) }
            composable(Routes.TIMETABLE) { TimetableScreen(navController) }
            composable(Routes.QIBLA) { QiblaScreen(navController) }
            composable(Routes.HIJRI) { HijriCalendarScreen(navController) }
            composable(Routes.TASBIH) { TasbihScreen(navController) }
            composable(Routes.QURAN) { QuranListScreen(navController) }
            composable(
                Routes.SURAH,
                arguments = listOf(navArgument("surahNumber") { type = NavType.IntType }),
            ) { entry ->
                SurahReaderScreen(navController, entry.arguments?.getInt("surahNumber") ?: 1)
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
