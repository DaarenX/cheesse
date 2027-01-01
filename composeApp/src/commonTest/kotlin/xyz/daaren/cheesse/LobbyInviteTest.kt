package xyz.daaren.cheesse

import xyz.daaren.cheesse.data.JoinInput
import xyz.daaren.cheesse.data.LobbyInvite
import xyz.daaren.cheesse.data.parseJoinInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LobbyInviteTest {
    private val token = "123e4567-e89b-12d3-a456-426614174000"

    @Test
    fun `a link contains the token and the encoded server in its fragment`() {
        val link = LobbyInvite(token, "https://chess.example.com:8443").toLink()

        assertEquals("https://cheesse.daaren.xyz/join#token=$token&server=https%3A%2F%2Fchess.example.com%3A8443", link)
    }

    @Test
    fun `links to insecure servers use http because browsers block mixed content`() {
        assertTrue(LobbyInvite(token, "http://192.168.0.5:8080").toLink().startsWith("http://cheesse.daaren.xyz/join#"))
    }

    @Test
    fun `an opened link leads to the same lobby`() {
        listOf("https://chess.example.com", "http://[::1]:8080", "https://example.com/a+b%20c&d=e/ü").forEach { server ->
            val invite = LobbyInvite(token, server)

            assertEquals<JoinInput>(JoinInput.Invite(invite), parseJoinInput(invite.toLink()))
        }
    }

    @Test
    fun `the fragment alone is enough`() {
        val invite = LobbyInvite(token, "https://example.com")

        assertEquals<JoinInput>(JoinInput.Invite(invite), parseJoinInput("#" + invite.toLink().substringAfter("#")))
    }

    @Test
    fun `anything that is not a link is a raw token`() {
        assertEquals<JoinInput>(JoinInput.Token(token), parseJoinInput(" $token\n"))
        assertEquals<JoinInput>(JoinInput.Token("something"), parseJoinInput("something"))
    }

    @Test
    fun `incomplete or manipulated links are invalid`() {
        val server = "https%3A%2F%2Fexample.com"
        val invalid =
            listOf(
                "https://cheesse.daaren.xyz/join",
                "https://cheesse.daaren.xyz/join#",
                "https://cheesse.daaren.xyz/join#token=$token",
                "https://cheesse.daaren.xyz/join#server=$server",
                "https://cheesse.daaren.xyz/join#token=abc&server=$server",
                "https://cheesse.daaren.xyz/join#token=$token&server=ftp%3A%2F%2Fexample.com",
                "https://cheesse.daaren.xyz/join#token=$token&server=example.com",
                "https://cheesse.daaren.xyz/join#token=$token&server=%",
            )
        invalid.forEach { assertEquals<JoinInput>(JoinInput.Invalid, parseJoinInput(it), it) }
    }
}
