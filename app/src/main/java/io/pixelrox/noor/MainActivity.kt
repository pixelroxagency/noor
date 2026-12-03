package io.pixelrox.noor

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.SettingsRepository
import io.pixelrox.noor.navigation.NoorNavHost
import io.pixelrox.noor.ui.theme.NoorTheme
import io.pixelrox.noor.util.LocaleHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Single-activity app. All navigation happens in [NoorNavHost].
 * The saved UI language is applied in attachBaseContext; when the user
 * picks another language in Settings the activity recreates so resources
 * reload in the new locale.
 */
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val language = runBlocking {
            SettingsRepository(newBase).settings.first().language
        }
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by NoorDeps.settingsRepository.settings.collectAsState(
                initial = NoorDeps.settingsRepository.defaultSettings,
            )
            val currentLocale = resources.configuration.locales[0].language
            LaunchedEffect(settings.language) {
                if (settings.language != currentLocale) recreate()
            }
            NoorTheme(settings = settings) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NoorNavHost()
                }
            }
        }
    }
}
