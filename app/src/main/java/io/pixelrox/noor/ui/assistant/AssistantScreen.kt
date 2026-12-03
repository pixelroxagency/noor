package io.pixelrox.noor.ui.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.AssistantException
import io.pixelrox.noor.data.AssistantRepository
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.navigation.Routes
import io.pixelrox.noor.ui.components.NoorTopBar
import kotlinx.coroutines.launch

private data class ChatMessage(val fromUser: Boolean, val text: String)

/**
 * Islamic AI assistant chat: Bangla answers with Quran/Hadith references,
 * a scholar-referral disclaimer footer, and a setup prompt (linking to
 * Settings) when no Gemini API key is set.
 */
@Composable
fun AssistantScreen(navController: NavController) {
    val settings by NoorDeps.settingsRepository.settings
        .collectAsState(initial = NoorDeps.settingsRepository.defaultSettings)
    val repo = remember { AssistantRepository(NoorDeps.gemini, NoorDeps.settingsRepository) }
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    // Typed error, not a plain boolean: before this every failure — retired
    // model, bad key, no internet — showed the same generic line, so the
    // user could not tell a valid key was failing because of the model.
    var errorKind by remember { mutableStateOf<AssistantException.Kind?>(null) }
    val listState = rememberLazyListState()

    fun send() {
        val question = input.trim()
        if (question.isBlank() || thinking) return
        messages.add(ChatMessage(fromUser = true, text = question))
        input = ""
        thinking = true
        errorKind = null
        scope.launch {
            runCatching { repo.ask(question) }
                .onSuccess { messages.add(ChatMessage(fromUser = false, text = it)) }
                .onFailure { e ->
                    errorKind = (e as? AssistantException)?.kind
                        ?: AssistantException.Kind.UNKNOWN
                }
            thinking = false
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.assistant_title), navController)
        if (messages.isEmpty()) {
            Text(
                stringResource(R.string.assistant_welcome),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages) { message ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(if (message.fromUser) R.string.assistant_you else R.string.assistant_ai),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(message.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (thinking) {
                item {
                    Text(
                        stringResource(R.string.assistant_thinking),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        errorKind?.let { kind ->
            Text(
                stringResource(
                    when (kind) {
                        AssistantException.Kind.NO_KEY -> R.string.assistant_error
                        AssistantException.Kind.INVALID_KEY -> R.string.assistant_error_invalid_key
                        AssistantException.Kind.NO_INTERNET -> R.string.assistant_error_no_internet
                        AssistantException.Kind.RATE_LIMITED -> R.string.assistant_error_rate_limited
                        AssistantException.Kind.MODEL_UNAVAILABLE -> R.string.assistant_error_model
                        AssistantException.Kind.BLOCKED -> R.string.assistant_error_blocked
                        AssistantException.Kind.UNKNOWN -> R.string.assistant_error
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (settings.geminiApiKey.isBlank()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    stringResource(R.string.assistant_no_key),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { navController.navigate(Routes.SETTINGS) },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text(stringResource(R.string.assistant_no_key_button)) }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(stringResource(R.string.assistant_hint)) },
                    modifier = Modifier.weight(1f),
                    singleLine = false,
                    maxLines = 4,
                )
                IconButton(onClick = ::send, enabled = input.isNotBlank() && !thinking) {
                    Icon(Icons.Filled.Send, contentDescription = stringResource(R.string.assistant_send))
                }
            }
        }
        Text(
            stringResource(R.string.assistant_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
