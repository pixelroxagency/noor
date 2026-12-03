package io.pixelrox.noor.ui.others

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.data.ZakatRepository
import io.pixelrox.noor.data.model.ZakatRecord
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** Zakat calculator: inputs, nisab display, result, save + history list. */
@Composable
fun ZakatScreen(navController: NavController) {
    val repo = NoorDeps.zakatRepository
    val history by repo.history.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var cash by remember { mutableStateOf("") }
    var goldGrams by remember { mutableStateOf("") }
    var silverGrams by remember { mutableStateOf("") }
    var goldPrice by remember { mutableStateOf("") }
    var silverPrice by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ZakatRecord?>(null) }
    var savedNote by remember { mutableStateOf(false) }
    var calcError by remember { mutableStateOf(false) }

    val money = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 } }
    fun num(text: String): Double = normalizeDigits(text).toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalAssets = num(cash) + num(goldGrams) * num(goldPrice) + num(silverGrams) * num(silverPrice)
    val nisab = minOf(
        ZakatRepository.GOLD_NISAB_GRAMS * num(goldPrice),
        ZakatRepository.SILVER_NISAB_GRAMS * num(silverPrice),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.zakat_title), navController)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.zakat_price_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Text(
                    stringResource(R.string.zakat_nisab_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZakatField(stringResource(R.string.zakat_cash), cash) { cash = it }
                    ZakatField(stringResource(R.string.zakat_gold_grams), goldGrams) { goldGrams = it }
                    ZakatField(stringResource(R.string.zakat_silver_grams), silverGrams) { silverGrams = it }
                    ZakatField(stringResource(R.string.zakat_gold_price), goldPrice) { goldPrice = it }
                    ZakatField(stringResource(R.string.zakat_silver_price), silverPrice) { silverPrice = it }
                    Button(
                        onClick = {
                            savedNote = false
                            calcError = false
                            scope.launch {
                                // A failed save must show an error, never
                                // crash the app (reported 2026-12-03: the
                                // app closed when "Calculate" was tapped).
                                runCatching {
                                    repo.calculate(
                                        cash = num(cash),
                                        goldGrams = num(goldGrams),
                                        silverGrams = num(silverGrams),
                                        goldPrice = num(goldPrice),
                                        silverPrice = num(silverPrice),
                                    )
                                }.onSuccess {
                                    result = it
                                    savedNote = true // calculate() also saves to history
                                }.onFailure {
                                    calcError = true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.zakat_calculate)) }
                    if (calcError) {
                        Text(
                            stringResource(R.string.zakat_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            result?.let { r ->
                item {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.zakat_total_assets, money.format(totalAssets)), style = MaterialTheme.typography.bodyLarge)
                            Text(stringResource(R.string.zakat_nisab, money.format(nisab)), style = MaterialTheme.typography.bodyLarge)
                            if (r.zakatDue > 0) {
                                Text(stringResource(R.string.zakat_due, money.format(r.zakatDue)), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            } else {
                                Text(stringResource(R.string.zakat_below_nisab), style = MaterialTheme.typography.bodyLarge)
                            }
                            if (savedNote) Text(stringResource(R.string.zakat_saved), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.zakat_history)) }
            if (history.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.zakat_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(history) { record ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
                                .withZone(ZoneId.systemDefault())
                                .format(Instant.ofEpochMilli(record.timestampMillis)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            stringResource(R.string.zakat_due, money.format(record.zakatDue)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { scope.launch { repo.deleteRecord(record.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                    }
                }
            }
        }
    }
}

@Composable
private fun ZakatField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.isEmpty() || normalizeDigits(it).toDoubleOrNull() != null) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Bengali (০-৯) and Arabic-Indic (٠-٩) digits to Latin digits, so amounts
 * typed on a Bengali keyboard parse — the old filter rejected them, so a
 * Bengali-digit amount could not be entered at all. Commas (thousands
 * separators) are dropped; "." stays the decimal separator.
 */
private fun normalizeDigits(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        when (ch) {
            in '০'..'৯' -> sb.append('0' + (ch - '০'))
            in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
            ',' -> Unit // thousands separator: drop
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}
