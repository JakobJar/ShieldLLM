package dev.stiel.privatellm.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.stiel.privatellm.model.Author
import dev.stiel.privatellm.model.Message

@Composable
fun MessageBubble(message: Message) {
    val bubbleColor = if (message.author == Author.USER) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    val horizontalArrangement = if (message.author == Author.USER) {
        Arrangement.End
    } else {
        Arrangement.Start
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement
    ) {
        Text(
            text = message.text,
            modifier = Modifier
                .background(bubbleColor, RoundedCornerShape(16.dp))
                .padding(16.dp),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}