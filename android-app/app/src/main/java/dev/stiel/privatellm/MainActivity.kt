package dev.stiel.privatellm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.stiel.privatellm.model.Author
import dev.stiel.privatellm.model.Message
import dev.stiel.privatellm.ui.component.MessageBubble
import dev.stiel.privatellm.ui.component.PromptInput
import dev.stiel.privatellm.ui.theme.PrivateLLMTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val client = PrivateLLMClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrivateLLMTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ChatScreen(client, modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun ChatScreen(client: PrivateLLMClient = PrivateLLMClient(), modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }
    val messages = remember {
        mutableStateListOf(
            Message("Hello! How can I help you?", Author.LLM)
        )
    }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages) { message ->
                MessageBubble(message)
            }
        }

        PromptInput(
            text = text,
            onTextChange = { text = it },
            onSend = {
                if (text.isNotBlank()) {
                    val userText = text
                    messages.add(Message(userText, Author.USER))
                    text = ""
                    coroutineScope.launch(Dispatchers.Default) {
                        try {
                            client.init(context)
                            val result = client.runInference(userText)
                            messages.add(Message(result, Author.LLM))
                        } catch (e: Exception) {
                            messages.add(Message("Error: " + (e.message ?: "Error"), Author.LLM))
                        }
                    }
                }
            }
        )

        LaunchedEffect(messages.size) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }
}


@Preview(showBackground = true)
@Composable
fun ChatScreenPreview() {
    PrivateLLMTheme {
        ChatScreen()
    }
}
