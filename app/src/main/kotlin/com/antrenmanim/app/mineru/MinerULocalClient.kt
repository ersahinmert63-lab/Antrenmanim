package com.antrenmanim.app.mineru

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class MinerUServerResponse(
    val fileName: String,
    val rawEnvelopeJson: String,
    val markdown: String
)

/**
 * Sadece aynı Wi-Fi / özel yerel ağdaki (RFC1918 / loopback / *.local) Mac MinerU
 * FastAPI sunucusuyla iletişim kuran isteğe bağlı istemci.
 */
object MinerULocalClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val healthClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val parseClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .callTimeout(210, TimeUnit.SECONDS)
        .build()

    fun isPrivateLanUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
        if (parsed.scheme != "http" && parsed.scheme != "https") return false
        val host = parsed.host.lowercase()
        if (host == "localhost" || host.endsWith(".local")) return true
        return try {
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
        } catch (_: Throwable) {
            false
        }
    }

    private fun normalizeBaseUrl(rawUrl: String): String =
        rawUrl.trim().trimEnd('/')

    suspend fun checkHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = normalizeBaseUrl(baseUrl)
        if (!isPrivateLanUrl(clean)) {
            return@withContext Result.failure(
                IllegalArgumentException("Güvenlik nedeniyle yalnızca yerel ağ (192.168.x.x / 10.x.x.x / localhost) adreslerine izin verilir.")
            )
        }
        try {
            val req = Request.Builder()
                .url("$clean/health")
                .get()
                .build()
            healthClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Sunucu hatası (HTTP ${resp.code})"))
                }
                val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                val ver = obj?.get("mineruVersion")?.jsonPrimitive?.contentOrNull ?: "4.x"
                val tier = obj?.get("tier")?.jsonPrimitive?.contentOrNull ?: "standard"
                Result.success("Bağlantı başarılı (MinerU $ver, tier: $tier)")
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Bağlanılamadı: ${t.message ?: t.javaClass.simpleName}"))
        }
    }

    suspend fun parsePdf(
        baseUrl: String,
        pdfBytes: ByteArray,
        fileName: String
    ): Result<MinerUServerResponse> = withContext(Dispatchers.IO) {
        val clean = normalizeBaseUrl(baseUrl)
        if (!isPrivateLanUrl(clean)) {
            return@withContext Result.failure(
                IllegalArgumentException("Yalnızca yerel ağ (LAN) sunucu adreslerine izin verilir.")
            )
        }
        try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    name = "file",
                    filename = fileName.ifBlank { "program.pdf" },
                    body = pdfBytes.toRequestBody("application/pdf".toMediaType())
                )
                .build()

            val req = Request.Builder()
                .url("$clean/parse")
                .post(body)
                .build()

            parseClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("MinerU sunucu hatası (HTTP ${resp.code})")
                    )
                }
                val obj = json.parseToJsonElement(rawBody).jsonObject
                val md = obj["markdown"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val respName = obj["fileName"]?.jsonPrimitive?.contentOrNull ?: fileName
                Result.success(
                    MinerUServerResponse(
                        fileName = respName,
                        rawEnvelopeJson = rawBody,
                        markdown = md
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("MinerU sunucusuna ulaşılamadı: ${t.message ?: t.javaClass.simpleName}"))
        }
    }
}
