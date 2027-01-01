package xyz.daaren.cheesse.data

import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.encodeURLParameter

/** Everything that is needed to join a lobby. As a link, it opens the web client. */
data class LobbyInvite(
    val token: String,
    val server: String,
) {
    /** The data is in the fragment, so that the token is not sent to the host of the web client. */
    fun toLink(): String {
        // Browsers block requests to an insecure server from a secure page.
        val scheme = server.substringBefore("://")
        return "$scheme://$WEB_CLIENT_HOST/join#$TOKEN=$token&$SERVER=${server.encodeURLParameter()}"
    }

    companion object {
        private const val WEB_CLIENT_HOST = "cheesse.daaren.xyz"
        private const val TOKEN = "token"
        private const val SERVER = "server"
        private val Uuid = Regex("""[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}""", RegexOption.IGNORE_CASE)

        /** Only looks at the fragment, because the web client may also be hosted elsewhere. Null if something is missing or wrong. */
        internal fun parse(link: String): LobbyInvite? {
            val values = link.substringAfter('#', "").split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
            val token = values[TOKEN]?.takeIf(Uuid::matches) ?: return null
            val server = values[SERVER]?.let(::decodeOrNull)?.let(::parseServerUrl) ?: return null
            return LobbyInvite(token, server)
        }

        private fun decodeOrNull(encoded: String): String? = runCatching { encoded.decodeURLQueryComponent() }.getOrNull()
    }
}

/** What a player entered or opened in order to join a game. */
sealed interface JoinInput {
    /** Belongs to a lobby on the configured server. */
    data class Token(
        val token: String,
    ) : JoinInput

    data class Invite(
        val invite: LobbyInvite,
    ) : JoinInput

    /** Looks like a link, but does not lead to a lobby. */
    data object Invalid : JoinInput
}

fun parseJoinInput(input: String): JoinInput {
    val text = input.trim()
    val isLink = '#' in text || '/' in text
    if (!isLink) return JoinInput.Token(text)
    return LobbyInvite.parse(text)?.let(JoinInput::Invite) ?: JoinInput.Invalid
}
