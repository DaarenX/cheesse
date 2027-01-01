package xyz.daaren.cheesse

import xyz.daaren.cheesse.data.isOnThisDevice
import xyz.daaren.cheesse.data.parseServerUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerUrlTest {
    @Test
    fun `http and https addresses with a host are accepted`() {
        listOf("http://127.0.0.1:8080", "https://chess.example.com", "http://[::1]:8080", "https://example.com/chess").forEach {
            assertEquals(it, parseServerUrl(it))
        }
    }

    @Test
    fun `equal addresses are stored in the same form`() {
        assertEquals("https://chess.example.com", parseServerUrl("  HTTPS://Chess.Example.com/ "))
        assertEquals("https://example.com/Chess", parseServerUrl("https://example.com/Chess//"))
    }

    @Test
    fun `everything else is rejected`() {
        val invalid =
            listOf(
                "",
                "example.com",
                "localhost:8080",
                "ftp://example.com",
                "ws://example.com",
                "http://",
                "http:///games",
                "https://:8080",
                "http://example.com:port",
                "http://example.com:99999",
                "http://exa mple.com",
                "http://example.com?x=1",
                "http://example.com#top",
                "https://trusted.example@evil.example",
                "javascript:alert(1)",
            )
        invalid.forEach { assertNull(parseServerUrl(it), it) }
    }

    @Test
    fun `loopback addresses are only reachable from this device`() {
        listOf(
            "http://localhost:8080",
            "http://127.0.0.1:8080",
            "http://127.1.2.3",
            "http://[::1]:8080",
            "https://chess.localhost",
        ).forEach {
            assertTrue(isOnThisDevice(it), it)
        }
        listOf("http://192.168.0.5:8080", "https://localhost.example.com", "https://example.com/localhost").forEach {
            assertFalse(isOnThisDevice(it), it)
        }
    }
}
