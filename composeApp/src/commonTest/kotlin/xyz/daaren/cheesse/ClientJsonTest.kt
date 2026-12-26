package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.network.clientJson
import kotlin.test.Test
import kotlin.test.assertEquals

class ClientJsonTest {
    @Test
    fun `message types from newer servers decode to unknown`() {
        val payload = """{"type":"xyz.daaren.cheesse.api.ServerMessage.FromTheFuture","field":{"nested":[1,2]}}"""

        assertEquals<ServerMessage>(ServerMessage.Unknown, clientJson.decodeFromString<ServerMessage>(payload))
    }

    @Test
    fun `known message types still decode`() {
        val payload = """{"type":"xyz.daaren.cheesse.api.ServerMessage.Error","message":"no","newField":1}"""

        assertEquals<ServerMessage>(ServerMessage.Error("no"), clientJson.decodeFromString<ServerMessage>(payload))
    }
}
