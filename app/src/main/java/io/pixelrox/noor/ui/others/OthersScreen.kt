package io.pixelrox.noor.ui.others

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.SectionTitle

private data class OthersItem(
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val route: String,
)

/** Others hub: every tool, guide and service that is not in the footer. */
@Composable
fun OthersScreen(navController: NavController) {
    val items = listOf(
        OthersItem(R.string.others_timetable, R.string.others_timetable_desc, Icons.Filled.List, Routes.TIMETABLE),
        OthersItem(R.string.others_qibla, R.string.others_qibla_desc, Icons.Filled.Explore, Routes.QIBLA),
        OthersItem(R.string.others_hijri, R.string.others_hijri_desc, Icons.Filled.DateRange, Routes.HIJRI),
        OthersItem(R.string.others_tasbih, R.string.others_tasbih_desc, Icons.Filled.Loop, Routes.TASBIH),
        OthersItem(R.string.others_tracker, R.string.others_tracker_desc, Icons.Filled.Check, Routes.TRACKER),
        OthersItem(R.string.others_qaza, R.string.others_qaza_desc, Icons.Filled.Refresh, Routes.QAZA),
        OthersItem(R.string.others_zakat, R.string.others_zakat_desc, Icons.Filled.AttachMoney, Routes.ZAKAT),
        OthersItem(R.string.others_mosques, R.string.others_mosques_desc, Icons.Filled.Place, Routes.MOSQUES),
        OthersItem(R.string.others_halal, R.string.others_halal_desc, Icons.Filled.Restaurant, Routes.HALAL),
        OthersItem(R.string.others_ramadan, R.string.others_ramadan_desc, Icons.Filled.AccessTime, Routes.RAMADAN),
        OthersItem(R.string.others_names, R.string.others_names_desc, Icons.Filled.Star, Routes.NAMES),
        OthersItem(R.string.others_hajj, R.string.others_hajj_desc, Icons.Filled.Book, Routes.HAJJ),
        OthersItem(R.string.others_makkah, R.string.others_makkah_desc, Icons.Filled.PlayArrow, Routes.MAKKAH),
        OthersItem(R.string.others_landmarks, R.string.others_landmarks_desc, Icons.Filled.AccountBalance, Routes.LANDMARKS),
        OthersItem(R.string.others_learn, R.string.others_learn_desc, Icons.Filled.School, Routes.LEARN),
        OthersItem(R.string.others_assistant, R.string.others_assistant_desc, Icons.Filled.Favorite, Routes.ASSISTANT),
        OthersItem(R.string.others_widget, R.string.others_widget_desc, Icons.Filled.GridView, Routes.WIDGET),
    )
    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle(stringResource(R.string.others_title))
        Text(
            text = stringResource(R.string.others_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(item.route) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            stringResource(item.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(item.descRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
