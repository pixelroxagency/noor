package io.pixelrox.noor.ui.hadith

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.model.HADITH_BOOKS
import io.pixelrox.noor.data.model.HadithBook
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import io.pixelrox.noor.ui.components.SectionTitle

/**
 * The 8 hadith collections, with an advanced search card on top:
 * pick a collection from an editable dropdown (typing filters the 8
 * books by English or Arabic name), enter a hadith number, and jump
 * straight to the page holding that hadith (10 hadiths per page, so
 * page = (number - 1) / 10 + 1). Tapping a book still opens the reader
 * at page 1, as before.
 *
 * There is no full-text search for Hadith: this app's Hadith API
 * serves single hadiths by number only (static JSON files), so only
 * book + number search is possible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HadithBooksScreen(navController: NavController) {
    var bookQuery by remember { mutableStateOf("") }
    var bookExpanded by remember { mutableStateOf(false) }
    var selectedBook by remember { mutableStateOf<HadithBook?>(null) }
    var hadithText by remember { mutableStateOf("") }
    var hadithInvalid by remember { mutableStateOf(false) }

    val filteredBooks = remember(bookQuery) {
        val q = bookQuery.trim()
        if (q.isEmpty()) HADITH_BOOKS
        else HADITH_BOOKS.filter {
            it.nameEnglish.contains(q, ignoreCase = true) || it.nameArabic.contains(q)
        }
    }

    Scaffold(
        topBar = { NoorTopBar(stringResource(R.string.hadith_title), navController) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = bookExpanded,
                            onExpandedChange = { bookExpanded = it },
                        ) {
                            OutlinedTextField(
                                value = bookQuery,
                                onValueChange = { text ->
                                    bookQuery = text
                                    bookExpanded = true
                                    val picked = selectedBook
                                    if (picked != null && text != picked.nameEnglish) {
                                        selectedBook = null
                                        hadithText = ""
                                        hadithInvalid = false
                                    }
                                },
                                label = { Text(stringResource(R.string.hadith_search_book)) },
                                singleLine = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bookExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = bookExpanded,
                                onDismissRequest = { bookExpanded = false },
                                modifier = Modifier.heightIn(max = 320.dp),
                            ) {
                                filteredBooks.forEach { book ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(book.nameEnglish, style = MaterialTheme.typography.bodyLarge)
                                                Text(
                                                    book.nameArabic,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedBook = book
                                            bookQuery = book.nameEnglish
                                            hadithText = ""
                                            hadithInvalid = false
                                            bookExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        val book = selectedBook
                        if (book != null) {
                            OutlinedTextField(
                                value = hadithText,
                                onValueChange = {
                                    hadithText = it.filter { ch -> ch.isDigit() }
                                    hadithInvalid = false
                                },
                                label = { Text(stringResource(R.string.hadith_search_number)) },
                                singleLine = true,
                                isError = hadithInvalid,
                                supportingText = if (hadithInvalid) {
                                    { Text(stringResource(R.string.hadith_search_number_invalid, book.totalHadiths)) }
                                } else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    val number = hadithText.toIntOrNull()
                                    if (number == null || number !in 1..book.totalHadiths) {
                                        hadithInvalid = true
                                    } else {
                                        // 10 hadiths per page: 1-10 -> page 1, 11-20 -> page 2.
                                        val page = (number - 1) / 10 + 1
                                        navController.navigate(Routes.hadithReader(book.slug, page))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.hadith_search_go)) }
                        }
                    }
                }
            }
            item {
                SectionTitle(stringResource(R.string.hadith_books_subtitle))
            }
            items(HADITH_BOOKS) { book ->
                HadithBookCard(
                    book = book,
                    onClick = { navController.navigate(Routes.hadithReader(book.slug, 1)) },
                )
            }
        }
    }
}

@Composable
private fun HadithBookCard(book: HadithBook, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Filled.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(book.nameEnglish, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.hadith_count, book.totalHadiths),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                book.nameArabic,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.End,
            )
        }
    }
}
