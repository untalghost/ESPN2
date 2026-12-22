package com.futboltv.espn

import com.futboltv.espn.data.iptv.premium.ListaPremiumClient
import com.futboltv.espn.data.iptv.premium.PremiumM3uAutoManager
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListaPremiumClientTest {

    @Test
    fun testExtractTokenFromUrl() {
        val token = ListaPremiumClient.extractTokenFromUrl(
            "https://listapremium.myscreencol.workers.dev/lista.m3u?token=L3DMQ6jRdhFBRRCa6XZD"
        )
        assertEquals("L3DMQ6jRdhFBRRCa6XZD", token)
        assertNull(ListaPremiumClient.extractTokenFromUrl("https://example.com/lista.m3u"))
        assertNull(ListaPremiumClient.extractTokenFromUrl(null))
    }

    @Test
    fun testParseExpiresAtMillisFromIso() {
        val millis = ListaPremiumClient.parseExpiresAtMillis(
            expiresAtIso = "2026-12-07T18:36:49.809Z",
            remainingSeconds = 180L,
            nowMillis = 1_000_000L
        )
        assertTrue(millis > 1_700_000_000_000L)
    }

    @Test
    fun testParseExpiresAtMillisFallbackToSeconds() {
        val now = 1_700_000_000_000L
        val millis = ListaPremiumClient.parseExpiresAtMillis(
            expiresAtIso = null,
            remainingSeconds = 180L,
            nowMillis = now
        )
        assertEquals(now + 180_000L, millis)
    }

    @Test
    fun testGenerateTokenParsesValidJson() = runTest {
        val jsonBody = """
            {"ok":true,"url":"https://listapremium.myscreencol.workers.dev/lista.m3u?token=ABC123","token":"ABC123","expires_at":"2026-12-04T18:39:32.915Z","ttl_seconds":180}
        """.trimIndent()
        val client = ListaPremiumClient(okHttpClient = mockClient(200, jsonBody))

        val result = client.generateToken()
        assertTrue(result.isSuccess)
        val data = result.getOrThrow()
        assertTrue(data.ok)
        assertEquals("ABC123", data.token)
        assertEquals("https://listapremium.myscreencol.workers.dev/lista.m3u?token=ABC123", data.url)
        assertEquals(180L, data.ttlSeconds)
    }

    @Test
    fun testCheckTokenParsesExpiredJson() = runTest {
        val jsonBody = """{"ok":false,"reason":"expired"}"""
        val client = ListaPremiumClient(okHttpClient = mockClient(200, jsonBody))

        val result = client.checkToken("OLD_TOKEN")
        assertTrue(result.isSuccess)
        val data = result.getOrThrow()
        assertFalse(data.ok)
        assertEquals("expired", data.reason)
    }

    @Test
    fun testCheckTokenHandlesHttpError() = runTest {
        val client = ListaPremiumClient(okHttpClient = mockClient(500, "Internal Server Error"))
        val result = client.checkToken("ANY_TOKEN")
        assertTrue(result.isFailure)
    }

    @Test
    fun testGenerateTokenRetriesDirectWhenProxyFails() = runTest {
        var attempts = 0
        val jsonBody = """
            {"ok":true,"url":"https://listapremium.myscreencol.workers.dev/lista.m3u?token=DIRECT1","token":"DIRECT1","ttl_seconds":180}
        """.trimIndent()
        val interceptor = Interceptor { chain ->
            attempts++
            if (attempts == 1) {
                throw java.net.ConnectException("Failed to connect to /192.168.0.10:8080")
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(jsonBody.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val baseClient = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val client = ListaPremiumClient(okHttpClient = baseClient)

        val result = client.generateToken()
        assertTrue(result.isSuccess)
        assertEquals("DIRECT1", result.getOrThrow().token)
        assertEquals(2, attempts)
    }

    @Test
    fun testFormatRemainingTime() {
        val now = 1_000_000L
        assertEquals("2h 01m 05s", PremiumM3uAutoManager.formatRemainingTime(now + 7265_000L, now))
        assertEquals("03m 00s", PremiumM3uAutoManager.formatRemainingTime(now + 180_000L, now))
        assertEquals("Expirado", PremiumM3uAutoManager.formatRemainingTime(now - 1_000L, now))
    }

    private fun mockClient(code: Int, body: String): OkHttpClient {
        val interceptor = Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }
}
