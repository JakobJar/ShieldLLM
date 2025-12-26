package dev.stiel.privatellm

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import dev.stiel.privatellm.model.InferenceRequest
import dev.stiel.privatellm.model.InferenceResponse
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.nio.LongBuffer
import java.util.concurrent.TimeUnit

class PrivateLLMClient() {
    private val ortEnv = OrtEnvironment.getEnvironment()
    private var inputSession: OrtSession? = null
    private var outputSession: OrtSession? = null

    private var tokenizer: LLMTokenizer? = null
    private val privacyShield: PrivacyShield = PrivacyShield(epsilon = 10f, sensitivity = 1f)

    private var initialized: Boolean = false

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun init(context: Context) {
        if (initialized) {
            return
        }

        val inputPath = copyAssetToFile(context, "gemma_input.onnx")
        copyAssetToFile(context, "gemma_input.onnx.data")
        val outputPath = copyAssetToFile(context, "gemma_output.onnx")
        copyAssetToFile(context, "gemma_output.onnx.data")

        inputSession = ortEnv.createSession(inputPath)
        outputSession = ortEnv.createSession(outputPath)

        tokenizer = LLMTokenizer()
        tokenizer?.init(context)
        initialized = true
    }

    private fun copyAssetToFile(context: Context, fileName: String): String {
        val file = File(context.filesDir, fileName)
        // Avoid copying if file already exists and is not empty
        if (file.exists() && file.length() > 0) {
            return file.absolutePath
        }

        context.assets.open(fileName).use { inputStream ->
            FileOutputStream(file).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }
        return file.absolutePath
    }

    /**
     * Run inference on the LLM with the given text
     * This method creates a maximum of 50 tokens,
     * decodes the output and returns the result
     */
    fun runInference(text: String): String {
        assertInitialized()

        val prompt = "<bos><start_of_turn>user\n$text<end_of_turn>\n<start_of_turn>model\n"
        Log.d("LLM", "Prompt: $prompt")

        var tokenIds = tokenizer!!.tokenize(prompt)
        var outputTokenIds = longArrayOf()
        // Run for a maximum of 50 times
        for (i in 0 until 50) {
            // Run model with current history
            val nextTokenId = runInference(tokenIds)

            // Close if EOS token is generated
            if (nextTokenId == 1L || nextTokenId == 106L) break

            // Append to history for next iteration
            tokenIds += nextTokenId
            outputTokenIds += nextTokenId
        }
        val result = tokenizer!!.decode(outputTokenIds)
        Log.d("LLM", "Output: $result")
        return result
    }

    /**
     * Run inference on the LLM with the given token IDs
     * This method only a single token at a time
     */
    fun runInference(tokenIds: LongArray): Long {
        assertInitialized()

        val shape = longArrayOf(1, tokenIds.size.toLong())
        val inputBuffer = LongBuffer.wrap(tokenIds)
        val inputTensor = OnnxTensor.createTensor(ortEnv, inputBuffer, shape)

        // Create an Attention Mask (all 1s)
        val maskBuffer = LongBuffer.allocate(tokenIds.size)
        repeat(tokenIds.size) { maskBuffer.put(1L) }
        maskBuffer.flip()
        val maskTensor = OnnxTensor.createTensor(ortEnv, maskBuffer, shape)

        // Try adding the mask to the inputs
        val inputs = mutableMapOf("input_ids" to inputTensor)
        if (inputSession!!.inputNames.contains("attention_mask")) {
            inputs["attention_mask"] = maskTensor
        }

        // Run first layer
        val processedInput = inputSession!!.run(inputs)
        val hiddenState = processedInput[0].value as Array<Array<FloatArray>>
        // Apply noise to hidden state for better privacy
        privacyShield.applyNoise(hiddenState)

        val request = InferenceRequest(hiddenState)

        // Send to Server
        val serverResponse = sendToServer(request)
        val receivedState = serverResponse.processedHiddenStates

        val serverTensor = OnnxTensor.createTensor(ortEnv, receivedState)
        val finalResult = outputSession!!.run(mapOf("hidden_states_in" to serverTensor))

        val logits = finalResult[0].value as Array<Array<FloatArray>>

        // The logit with the highest value is the predicted token
        return logits.last().last().withIndex().maxBy { it.value }.index.toLong()
    }

    private fun sendToServer(data: InferenceRequest): InferenceResponse {
        val json = Json.encodeToString(data).toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("http://192.168.1.100:8000/process")
            .post(json)
            .build();
        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body.string()
            return Json.decodeFromString<InferenceResponse>(responseBody)
        }
    }

    private fun assertInitialized() {
        if (!initialized) {
            throw IllegalStateException("LLMClient not initialized")
        }
    }
}