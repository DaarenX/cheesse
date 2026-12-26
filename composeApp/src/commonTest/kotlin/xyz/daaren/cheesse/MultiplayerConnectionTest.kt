package xyz.daaren.cheesse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.MultiplayerGameSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What an online session does when its connection drops or the server rejects a move. */
@OptIn(ExperimentalCoroutinesApi::class)
class MultiplayerConnectionTest {
    private val connection = FakeGameSessionConnection()

    @Test
    fun `the session exposes the connection state`() =
        runTest {
            val session = session()
            connection.state.value = ConnectionState.Reconnecting
            assertEquals(ConnectionState.Reconnecting, session.state.value.connection)
        }

    @Test
    fun `a snapshot after reconnecting replaces an unconfirmed move`() =
        runTest {
            val session = session()
            connection.receive(ServerMessage.Snapshot(DEFAULT_FEN, listOf("e2e4", "e7e5")))
            session.sendMove("g1f3")
            connection.state.value = ConnectionState.Reconnecting
            connection.state.value = ConnectionState.Connected

            connection.receive(ServerMessage.Snapshot(DEFAULT_FEN, listOf("e2e4", "e7e5")))

            assertEquals(listOf("e2e4", "e7e5"), session.state.value.history.movesUci)
        }

    @Test
    fun `an error rolls back to the last confirmed history`() =
        runTest {
            val session = session()
            connection.receive(ServerMessage.Move(fen = "", startFen = DEFAULT_FEN, movesUci = listOf("e2e4", "e7e5")))
            session.sendMove("g1f3")
            assertEquals(3, session.state.value.history.movesUci.size)

            connection.receive(ServerMessage.Error("It is not your turn"))

            assertEquals(listOf("e2e4", "e7e5"), session.state.value.history.movesUci)
        }

    @Test
    fun `moves are ignored while disconnected`() =
        runTest {
            val session = session()
            connection.state.value = ConnectionState.Reconnecting

            session.sendMove("e2e4")

            assertTrue(connection.sent.isEmpty())
            assertTrue(
                session.state.value.history.movesUci
                    .isEmpty(),
            )
        }

    @Test
    fun `closing the session closes the connection`() =
        runTest {
            session().close()
            assertTrue(connection.isClosed)
        }

    private fun TestScope.session() =
        MultiplayerGameSession(PlayerColor.WHITE, connection, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
}
