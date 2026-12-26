package com.antrenmanim.app.ai

import android.util.Log
import com.antrenmanim.parser.ai.AiAnalysisProvider
import com.antrenmanim.parser.ai.AiProgramResponse
import com.antrenmanim.parser.ai.AiPromptBuilder
import com.antrenmanim.parser.ai.AiProviderOutcome
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.ParsedProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * İsteğe bağlı Bulut Gemini AI analizörü (Interactions API v1beta).
 * - Birincil model: `gemini-helium` (`thinking_level = "minimal"` ile hızlı ve deterministik JSON).
 * - Yedek model: `gemini-3.5-flash-lite` (model bulunamazsa / 404).
 * - `store = false`; API anahtarı asla loglanmaz veya koda gömülmez.
 */
class GeminiCloudAnalyzer(
    private val keyStore: SecureApiKeyStore,
    private val isEnabled: () -> Boolean,
    private val hasConsent: () -> Boolean
) : AiAnalysisProvider {

    override val label: String = "Gemini Bulut"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(150, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun analyze(
        pages: List<ExtractedPage>,
        preliminary: ParsedProgram,
        promptText: String
    ): AiProviderOutcome = withContext(Dispatchers.IO) {
        if (!isEnabled() || !hasConsent()) {
            return@withContext AiProviderOutcome.Skipped("Bulut AI kapalı veya onay verilmedi")
        }
        val apiKey = keyStore.getApiKey()
            ?: return@withContext AiProviderOutcome.Unavailable(label, "API anahtarı tanımlı değil")

        // Önce gemini-helium, 404/model hatası dönerse gemini-3.5-flash-lite dene
        val primary = callModel(PRIMARY_MODEL, apiKey, promptText)
        if (primary is CallResult.Success) {
            return@withContext AiProviderOutcome.Success(label, primary.response)
        }
        if (primary is CallResult.ModelNotFound) {
            Log.w(TAG, "Model $PRIMARY_MODEL unavailable (${primary.reason}); falling back to $FALLBACK_MODEL")
            val fallback = callModel(FALLBACK_MODEL, apiKey, promptText)
            return@withContext when (fallback) {
                is CallResult.Success -> AiProviderOutcome.Success(label, fallback.response)
                is CallResult.ModelNotFound -> AiProviderOutcome.Unavailable(label, fallback.reason)
                is CallResult.Failure -> AiProviderOutcome.Unavailable(label, fallback.reason)
            }
        }
        val failure = primary as CallResult.Failure
        AiProviderOutcome.Unavailable(label, failure.reason)
    }

    private sealed interface CallResult {
        data class Success(val response: AiProgramResponse) : CallResult
        data class ModelNotFound(val reason: String) : CallResult
        data class Failure(val reason: String) : CallResult
    }

    private fun callModel(modelId: String, apiKey: String, promptText: String): CallResult {
        return try {
            val schemaElement = json.parseToJsonElement(AiPromptBuilder.STRICT_JSON_SCHEMA)
            val bodyJson = buildJsonObject {
                put("model", modelId)
                put("input", promptText)
                put("store", false)
                put("generation_config", buildJsonObject {
                    put("thinking_level", "minimal")
                    put("max_output_tokens", 32768)
                })
                put("response_format", buildJsonObject {
                    put("type", "text")
                    put("mime_type", "application/json")
                    put("schema", schemaElement)
                })
            }.toString()

            val request = Request.Builder()
                .url(ENDPOINT)
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("Api-Revision", API_REVISION)
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val snippet = rawBody.replace(Regex("\\s+"), " ").take(140)
                    Log.w(TAG, "Cloud AI HTTP ${response.code} on $modelId: $snippet")
                    return when (response.code) {
                        401, 403 -> CallResult.Failure("API anahtarı geçersiz veya yetkisiz (HTTP ${response.code})")
                        404 -> CallResult.ModelNotFound("Model bulunamadı (HTTP 404)")
                        429 -> CallResult.Failure("Kota doldu (HTTP 429)")
                        else -> CallResult.Failure("Sunucu hatası (HTTP ${response.code})")
                    }
                }

                val extractedText = extractOutputTextFromInteraction(rawBody)
                    ?: run {
                        Log.w(TAG, "Empty output text from $modelId")
                        return CallResult.Failure("Boş AI yanıtı alındı")
                    }

                val cleanJson = stripMarkdownFences(extractedText)
                val parsed = json.decodeFromString<AiProgramResponse>(cleanJson)
                CallResult.Success(parsed)
            }
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "Cloud AI timeout on $modelId: ${e.message}")
            CallResult.Failure("Zaman aşımı — PDF yanıtı uzun sürdü")
        } catch (e: UnknownHostException) {
            Log.w(TAG, "Cloud AI offline: ${e.message}")
            CallResult.Failure("İnternet bağlantısı yok")
        } catch (e: IOException) {
            Log.w(TAG, "Cloud AI network IO on $modelId: ${e.javaClass.simpleName}: ${e.message}")
            CallResult.Failure("Ağ hatası (${e.javaClass.simpleName})")
        } catch (e: Throwable) {
            Log.w(TAG, "Cloud AI parse error on $modelId: ${e.javaClass.simpleName}: ${e.message}")
            CallResult.Failure("AI yanıtı ayrıştırılamadı")
        }
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("```")) {
            trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        } else {
            trimmed
        }
    }

    private fun extractOutputTextFromInteraction(rawBody: String): String? {
        val root = json.parseToJsonElement(rawBody).jsonObject
        val textParts = mutableListOf<String>()

        // 1) Yeni Interactions API steps[].content[].text şeması
        root["steps"]?.jsonArray?.forEach { step ->
            val stepObj = step as? JsonObject ?: return@forEach
            if (stepObj["type"]?.jsonPrimitive?.contentOrNull != "model_output") return@forEach
            stepObj["content"]?.jsonArray?.forEach { item ->
                val obj = item as? JsonObject ?: return@forEach
                if (obj["type"]?.jsonPrimitive?.contentOrNull == "text") {
                    (obj["text"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { textParts.add(it) }
                }
            }
        }
        if (textParts.isNotEmpty()) return textParts.joinToString("")

        // 2) Alternatif outputs[].text şeması
        root["outputs"]?.jsonArray?.forEach { out ->
            val obj = out as? JsonObject ?: return@forEach
            if (obj["type"]?.jsonPrimitive?.contentOrNull == "text") {
                (obj["text"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { textParts.add(it) }
            }
        }
        return textParts.joinToString("").takeIf { it.isNotBlank() }
    }

    companion object {
        private const val TAG = "GeminiCloudAnalyzer"
        private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
        private const val PRIMARY_MODEL = "gemini-helium"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val API_REVISION = "2026-05-20"
    }
}
