package xyz.daaren.cheesse

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import xyz.daaren.cheesse.api.ClientMessage
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.ConnectionCloseReason
import xyz.daaren.cheesse.data.ConnectionState
import xyz.daaren.cheesse.data.ReconnectBackoff
import xyz.daaren.cheesse.data.ReconnectingGameConnection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val POLICY_VIOLATION: Short = 1008

@OptIn(ExperimentalCoroutinesApi::class)
class ReconnectingGameConnectionTest {
    private val connector = FakeGameSocketConnector()

    @Test
    fun `reconnects with growing delays after a drop`() =
        runTest {
            val connection = openConnection()
            assertEquals(ConnectionState.Connected, connection.state.value)

            val attemptTimes = mutableListOf<Long>()
            connector.onAttempt = { attemptTimes.add(currentTime / 1_000) }
            connector.isReachable = false
            connector.sockets.last().drop()
            runCurrent()
            assertEquals(ConnectionState.Reconnecting, connection.state.value)

            advanceTimeBy(36.seconds)
            assertEquals(listOf<Long>(1, 3, 7, 15, 25, 35), attemptTimes)

            connector.isReachable = true
            advanceTimeBy(10.seconds)
            assertEquals(ConnectionState.Connected, connection.state.value)
        }

    @Test
    fun `starts with a short delay again after a successful reconnect`() =
        runTest {
            openConnection()

            repeat(3) {
                connector.sockets.last().drop()
                advanceTimeBy(1.seconds + 1.milliseconds)
            }

            assertEquals(4, connector.attempts)
        }

    @Test
    fun `messages of all sockets arrive in order`() =
        runTest {
            val connection = openConnection()
            connector.sockets.last().receive(ServerMessage.Error("1"))
            connector.sockets.last().drop()
            advanceTimeBy(2.seconds)
            connector.sockets.last().receive(ServerMessage.Error("2"))

            assertEquals<List<ServerMessage>>(
                listOf(ServerMessage.Error("1"), ServerMessage.Error("2")),
                connection.messages.take(2).toList(),
            )
        }

    @Test
    fun `messages are not queued while disconnected`() =
        runTest {
            val connection = openConnection()
            assertTrue(connection.send(ClientMessage.Move("e2e4")))
            runCurrent()
            assertEquals<List<ClientMessage>>(listOf(ClientMessage.Move("e2e4")), connector.sockets.last().sent)

            connector.sockets.last().drop()
            runCurrent()
            assertFalse(connection.send(ClientMessage.Move("d2d4")))
            advanceTimeBy(2.seconds)

            assertEquals(2, connector.sockets.size)
            assertTrue(
                connector.sockets
                    .last()
                    .sent
                    .isEmpty(),
            )
        }

    @Test
    fun `does not retry when the server rejects the player`() =
        runTest {
            val connection = openConnection()

            connector.sockets.last().drop(POLICY_VIOLATION)
            advanceTimeBy(1.minutes)

            assertEquals(ConnectionState.Closed(ConnectionCloseReason.REJECTED), connection.state.value)
            assertEquals(1, connector.attempts)
        }

    @Test
    fun `a failed first attempt is reported and not retried`() =
        runTest {
            connector.isReachable = false
            val connection = newConnection()

            assertFailsWith<IllegalStateException> { connection.open() }
            advanceTimeBy(1.minutes)

            assertEquals(1, connector.attempts)
        }

    @Test
    fun `closing releases the socket and stops reconnecting`() =
        runTest {
            val connection = openConnection()

            repeat(2) { connection.close() }
            advanceTimeBy(1.minutes)

            assertEquals(ConnectionState.Closed(ConnectionCloseReason.LEFT), connection.state.value)
            assertTrue(connector.sockets.single().isReleased)
            assertEquals(1, connector.attempts)
        }

    @Test
    fun `closing while reconnecting stops further attempts`() =
        runTest {
            val connection = openConnection()
            connector.sockets.last().drop()
            runCurrent()

            connection.close()
            advanceTimeBy(1.minutes)

            assertEquals(1, connector.attempts)
        }

    @Test
    fun `cancelling open leaves no socket behind`() =
        runTest {
            val opening = launch { newConnection().open() }
            opening.cancel()
            advanceTimeBy(1.minutes)

            assertTrue(connector.sockets.all { it.isReleased })
        }

    private fun TestScope.newConnection() = ReconnectingGameConnection(connector, backgroundScope, ReconnectBackoff(NoJitter))

    private suspend fun TestScope.openConnection() = newConnection().also { it.open() }
}
