package xyz.daaren.cheesse.websocket.game

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.springframework.web.reactive.socket.CloseStatus
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.domain.game.AuthenticatedParticipant
import kotlin.test.Test
import kotlin.test.assertEquals

class GameConnectionTest {
    private val connection = GameConnection("session", AuthenticatedParticipant(1, 1, PlayerColor.WHITE), protocolVersion = 2)

    @Test
    fun `concurrent sends are all delivered`() =
        runBlocking {
            coroutineScope {
                repeat(8) { sender ->
                    launch(Dispatchers.Default) { repeat(500) { connection.send(ServerMessage.Error("$sender/$it")) } }
                }
            }
            connection.close(CloseStatus.NORMAL)

            val delivered = connection.outbound.toList()

            assertEquals(4000, delivered.distinct().size)
        }

    @Test
    fun `messages sent before closing are delivered and the first close status wins`() =
        runBlocking {
            connection.send(ServerMessage.GameStart)
            connection.close(CloseStatus.BAD_DATA)
            connection.close(CloseStatus.NORMAL)
            connection.send(ServerMessage.Error("too late"))

            assertEquals(listOf<OutboundFrame>(OutboundFrame.Message(ServerMessage.GameStart)), connection.outbound.toList())
            assertEquals(CloseStatus.BAD_DATA, connection.closeStatus)
        }
}
