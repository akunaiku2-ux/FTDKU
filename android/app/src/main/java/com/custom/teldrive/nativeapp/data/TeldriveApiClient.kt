package com.custom.teldrive.nativeapp.data

import androidx.annotation.Keep
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class TeldriveApiException(val statusCode: Int, message: String) : Exception(message)

@Keep
data class TeldriveFile(
    val id: String,
    val parentId: String?,
    val name: String,
    val kind: String,
    val mimeType: String?,
    val size: Long?,
    val encrypted: Boolean,
    val status: String,
    val modifiedAt: String,
    val generation: Long,
    val createdAt: String,
    val updatedAt: String,
    val parentPath: String?,
)

@Keep
data class TeldriveFilePage(val items: List<TeldriveFile>, val nextCursor: String?)

@Keep
data class TelegramLoginFlow(
    val flowId: String,
    val expiresAt: String,
    val passwordRequired: Boolean,
)

@Keep
data class TelegramQrFlow(
    val flowId: String,
    val expiresAt: String,
    val qrUrl: String?,
    val qrExpiresAt: String?,
    val state: String,
)

@Keep
data class TelegramAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Int,
)

sealed interface CodeVerificationResult {
    data class Authenticated(val tokens: TelegramAuthTokens) : CodeVerificationResult
    data class PasswordRequired(val flow: TelegramLoginFlow) : CodeVerificationResult
}

sealed interface QrPollResult {
    data class Authenticated(val tokens: TelegramAuthTokens) : QrPollResult
    data class Pending(val flow: TelegramQrFlow) : QrPollResult
}

/** Minimal native HTTP client for Teldrive's documented Telegram auth endpoints. */
class TeldriveApiClient(baseUrl: String) {
    private val apiBase: String

    init {
        val normalized = baseUrl.trimEnd('/')
        val uri = URI(normalized)
        require(
            uri.scheme == "http" && uri.host != null && uri.port in 1..65535 &&
                uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
                uri.path in listOf("", "/", "/api"),
        ) {
            "The engine URL must be an explicit loopback HTTP address and port without user info or query"
        }
        require(uri.host == "localhost" || uri.host == "127.0.0.1" || uri.host == "::1") {
            "The native app may only contact its local Teldrive engine"
        }
        apiBase = if (normalized.endsWith("/api")) normalized else "$normalized/api"
    }

    suspend fun listFiles(
        accessToken: String,
        parentId: String? = null,
        cursor: String? = null,
        limit: Int = 200,
    ): TeldriveFilePage = withContext(Dispatchers.IO) {
        require(accessToken.isNotBlank() && '\r' !in accessToken && '\n' !in accessToken) {
            "A valid access token is required"
        }
        require(limit in 1..2000) { "File page size must be between 1 and 2000" }
        val query = buildList {
            add("scope=folder")
            add("status=active")
            add("sort=name")
            add("order=asc")
            add("limit=$limit")
            parentId?.takeIf(String::isNotBlank)?.let { add("parentId=${encodeQuery(it)}") }
            cursor?.takeIf(String::isNotBlank)?.let { add("cursor=${encodeQuery(it)}") }
        }.joinToString("&")
        val response = request(
            "GET",
            "/v1/files?$query",
            body = null,
            bearerToken = accessToken,
        ).json()
        val items = response.getJSONArray("items")
        TeldriveFilePage(
            items = (0 until items.length()).map { index ->
                val item = items.getJSONObject(index)
                TeldriveFile(
                    id = item.getString("id"),
                    parentId = item.optionalString("parentId"),
                    name = item.getString("name"),
                    kind = item.getString("kind"),
                    mimeType = item.optionalString("mimeType"),
                    size = if (item.isNull("size") || !item.has("size")) null else item.getLong("size"),
                    encrypted = item.getBoolean("encryption"),
                    status = item.getString("status"),
                    modifiedAt = item.getString("modTime"),
                    generation = item.getLong("generation"),
                    createdAt = item.getString("createdAt"),
                    updatedAt = item.getString("updatedAt"),
                    parentPath = item.optionalString("parentPath"),
                )
            },
            nextCursor = response.optionalString("nextCursor"),
        )
    }

    suspend fun startPhoneLogin(phoneNumber: String): TelegramLoginFlow = withContext(Dispatchers.IO) {
        require(phoneNumber.matches(Regex("^\\+[1-9][0-9]{7,14}$"))) { "Phone number must use E.164 format" }
        val response = request("POST", "/v1/auth/telegram/start", JSONObject().put("phoneNumber", phoneNumber))
        parseLoginFlow(response.json())
    }

    suspend fun verifyCode(flowId: String, code: String): CodeVerificationResult = withContext(Dispatchers.IO) {
        require(flowId.isNotBlank() && code.isNotBlank()) { "Flow ID and login code are required" }
        val response = request(
            "POST",
            "/v1/auth/telegram/verify-code",
            JSONObject().put("flowId", flowId).put("code", code),
            acceptedStatuses = setOf(200, 202),
        )
        if (response.status == 200) {
            CodeVerificationResult.Authenticated(parseTokens(response.json()))
        } else {
            CodeVerificationResult.PasswordRequired(parseLoginFlow(response.json()))
        }
    }

    suspend fun verifyPassword(flowId: String, password: String): TelegramAuthTokens = withContext(Dispatchers.IO) {
        require(flowId.isNotBlank() && password.isNotEmpty()) { "Flow ID and password are required" }
        val response = request(
            "POST",
            "/v1/auth/telegram/verify-password",
            JSONObject().put("flowId", flowId).put("password", password),
        )
        parseTokens(response.json())
    }

    suspend fun startQrLogin(): TelegramQrFlow = withContext(Dispatchers.IO) {
        val response = request("POST", "/v1/auth/telegram/qr/start", JSONObject())
        parseQrFlow(response.json())
    }

    suspend fun pollQrLogin(flowId: String): QrPollResult = withContext(Dispatchers.IO) {
        require(flowId.isNotBlank()) { "QR flow ID is required" }
        val response = request(
            "POST",
            "/v1/auth/telegram/qr/poll",
            JSONObject().put("flowId", flowId),
            acceptedStatuses = setOf(200, 202),
        )
        if (response.status == 200) {
            QrPollResult.Authenticated(parseTokens(response.json()))
        } else {
            QrPollResult.Pending(parseQrFlow(response.json()))
        }
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        acceptedStatuses: Set<Int> = setOf(200, 201),
        bearerToken: String? = null,
    ): HttpResult {
        val connection = (URL(apiBase + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            instanceFollowRedirects = false
            doOutput = body != null
            setRequestProperty("Accept", "application/json")
            if (body != null) setRequestProperty("Content-Type", "application/json; charset=utf-8")
            bearerToken?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            body?.let { requestBody ->
                connection.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val input = if (status in 200..299) connection.inputStream else connection.errorStream
            val content = input?.use(::readLimited).orEmpty()
            if (status !in acceptedStatuses) {
                val message = runCatching {
                    val envelope = JSONObject(content)
                    envelope.optJSONObject("error")?.optString("message")?.takeIf(String::isNotBlank)
                        ?: envelope.optString("detail").takeIf(String::isNotBlank)
                }.getOrNull()
                throw TeldriveApiException(status, message ?: "Teldrive request failed with HTTP $status")
            }
            return HttpResult(status, content)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseLoginFlow(json: JSONObject) = TelegramLoginFlow(
        flowId = json.getString("flowId"),
        expiresAt = json.getString("expiresAt"),
        passwordRequired = json.optBoolean("passwordRequired", false),
    )

    private fun parseQrFlow(json: JSONObject) = TelegramQrFlow(
        flowId = json.getString("flowId"),
        expiresAt = json.getString("expiresAt"),
        qrUrl = json.optString("qrUrl").takeIf(String::isNotBlank),
        qrExpiresAt = json.optString("qrExpiresAt").takeIf(String::isNotBlank),
        state = json.optString("state", "pending"),
    )

    private fun parseTokens(json: JSONObject) = TelegramAuthTokens(
        accessToken = json.getString("accessToken"),
        refreshToken = json.getString("refreshToken"),
        expiresInSeconds = json.getInt("expiresIn"),
    )

    private fun HttpResult.json() = JSONObject(body)

    private data class HttpResult(val status: Int, val body: String)

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 10_000
        const val READ_TIMEOUT_MILLIS = 20_000
        const val MAX_RESPONSE_BYTES = 1_048_576

        fun readLimited(input: java.io.InputStream): String {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8_192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > MAX_RESPONSE_BYTES) {
                    throw IllegalStateException("Teldrive response exceeded the size limit")
                }
                output.write(buffer, 0, count)
            }
            return output.toString(Charsets.UTF_8.name())
        }
    }
}

private fun encodeQuery(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

private fun JSONObject.optionalString(name: String): String? =
    if (!has(name) || isNull(name)) null else optString(name).takeIf(String::isNotBlank)
