package com.custom.teldrive.nativeapp

import com.custom.teldrive.nativeapp.data.CodeVerificationResult
import com.custom.teldrive.nativeapp.data.QrPollResult
import com.custom.teldrive.nativeapp.data.TeldriveApiClient
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TeldriveApiClientTest {
    @Test
    fun listFilesUsesBearerAuthCursorPagingAndParsesOptionalMetadata() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(200).setBody("""
                {
                  "items": [{
                    "id": "file-1",
                    "name": "A photo.jpg",
                    "kind": "file",
                    "mimeType": "image/jpeg",
                    "encryption": false,
                    "status": "active",
                    "modTime": "2026-12-11T10:00:00Z",
                    "generation": 3,
                    "createdAt": "2026-12-10T10:00:00Z",
                    "updatedAt": "2026-12-11T10:00:00Z"
                  }],
                  "nextCursor": "cursor-next"
                }
            """.trimIndent()))
            val client = TeldriveApiClient(server.url("/").toString())

            val page = client.listFiles("access-token", parentId = "parent id", cursor = "cursor+/=", limit = 50)
            val request = server.takeRequest()

            assertEquals("GET", request.method)
            assertEquals("Bearer access-token", request.getHeader("Authorization"))
            assertEquals("/api/v1/files?scope=folder&status=active&sort=name&order=asc&limit=50&parentId=parent+id&cursor=cursor%2B%2F%3D", request.path)
            assertEquals("A photo.jpg", page.items.single().name)
            assertEquals("image/jpeg", page.items.single().mimeType)
            assertNull(page.items.single().size)
            assertEquals("cursor-next", page.nextCursor)
        }
    }

    @Test
    fun phoneLoginUsesNativeVersionedApiAndE164Payload() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(201).setBody("""
                {"flowId":"123e4567-e89b-12d3-a456-426614174000","expiresAt":"2026-12-11T15:00:00Z","passwordRequired":false}
            """.trimIndent()))
            val client = TeldriveApiClient(server.url("/api").toString())

            val flow = client.startPhoneLogin("+6281234567890")
            val request = server.takeRequest()

            assertEquals("POST", request.method)
            assertEquals("/api/v1/auth/telegram/start", request.path)
            assertEquals("+6281234567890", JSONObject(request.body.readUtf8()).getString("phoneNumber"))
            assertEquals("123e4567-e89b-12d3-a456-426614174000", flow.flowId)
        }
    }

    @Test
    fun verifyCodeHandlesBothTokenAndTwoFactorContinuationResponses() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(202).setBody("""
                {"flowId":"flow-1","expiresAt":"2026-12-11T15:00:00Z","passwordRequired":true}
            """.trimIndent()))
            server.enqueue(MockResponse().setResponseCode(200).setBody("""
                {"accessToken":"access","refreshToken":"refresh","tokenType":"Bearer","expiresIn":900}
            """.trimIndent()))
            val client = TeldriveApiClient(server.url("/").toString())

            val codeResult = client.verifyCode("flow-1", "12345")
            val passwordResult = client.verifyPassword("flow-1", "two-factor")

            val codeRequest = server.takeRequest()
            val passwordRequest = server.takeRequest()
            assertTrue(codeResult is CodeVerificationResult.PasswordRequired)
            assertEquals("/api/v1/auth/telegram/verify-code", codeRequest.path)
            assertEquals("access", passwordResult.accessToken)
            assertEquals("refresh", passwordResult.refreshToken)
            assertEquals("/api/v1/auth/telegram/verify-password", passwordRequest.path)
        }
    }

    @Test
    fun qrPollRetainsPendingStateForNativeQrScreen() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(202).setBody("""
                {"flowId":"qr-flow","expiresAt":"2026-12-11T15:00:00Z","state":"pending","qrUrl":"tg://login?token=abc"}
            """.trimIndent()))
            val result = TeldriveApiClient(server.url("/").toString()).pollQrLogin("qr-flow")
            assertTrue(result is QrPollResult.Pending)
            assertEquals("/api/v1/auth/telegram/qr/poll", server.takeRequest().path)
        }
    }

    @Test
    fun rejectsNonLoopbackEngineOrigins() {
        try {
            TeldriveApiClient("http://example.com:8080")
            throw AssertionError("non-loopback URL was accepted")
        } catch (_: IllegalArgumentException) {
            // Expected: auth headers and credentials must never be sent to arbitrary origins.
        }
    }
}
