package xyz.daaren.cheesse.websocket.game

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.springframework.stereotype.Component
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage

@Component
class GameMessageCodec {
    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    val moveExample: String = json.encodeToString<ClientMessage>(ClientMessage.Move("e2e4"))

    fun encode(message: ServerMessage): String = json.encodeToString<ServerMessage>(message)

    /** Returns null if [payload] is not a message this server knows. */
    fun decode(payload: String): ClientMessage? =
        try {
            json.decodeFromString<ClientMessage>(payload)
        } catch (_: SerializationException) {
            null
        }
}
