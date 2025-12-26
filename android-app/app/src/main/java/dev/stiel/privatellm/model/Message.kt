package dev.stiel.privatellm.model

enum class Author {
    USER, LLM
}

data class Message(
    val text: String,
    val author: Author
)