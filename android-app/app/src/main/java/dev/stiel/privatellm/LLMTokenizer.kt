package dev.stiel.privatellm

import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer
import android.content.Context
import java.io.File

class LLMTokenizer() {
    private var tokenizer: HuggingFaceTokenizer? = null

    fun init(context: Context) {
        val file = File(context.cacheDir, "tokenizer.json")
        context.assets.open("tokenizer.json").use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }

        tokenizer = HuggingFaceTokenizer.newInstance(file.toPath())
    }

    fun tokenize(text: String): LongArray {
        assertInitialized()
        val encoding = tokenizer!!.encode(text)
        return encoding.ids.sliceArray(IntRange(1, encoding.ids.size - 1))
    }

    fun decode(tokenIds: LongArray): String {
        assertInitialized()
        return tokenizer!!.decode(tokenIds)
    }

    private fun assertInitialized() {
        if (tokenizer == null) {
            throw IllegalStateException("Tokenizer not initialized")
        }
    }
}