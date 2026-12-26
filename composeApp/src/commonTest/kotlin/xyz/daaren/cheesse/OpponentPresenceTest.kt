package xyz.daaren.cheesse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.MultiplayerGameSession
import xyz.daaren.cheesse.data.OpponentPresence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class OpponentPresenceTest {
    private val connection = FakeGameSessionConnection()

    @Test
    fun `an opponent who disconnects has a deadline until they return`() =
        runTest {
            val session = session()

            connection.receive(ServerMessage.PlayerPresence(PlayerColor.BLACK, connected = false, forfeitInMs = 60_000))

            val absent = session.state.value.opponent
            assertFalse(absent.isConnected)
            assertEquals((-60).seconds, absent.forfeitAt?.elapsedNow())

            connection.receive(ServerMessage.PlayerPresence(PlayerColor.BLACK, connected = true))

            assertEquals(OpponentPresence(), session.state.value.opponent)
        }

    @Test
    fun `the own presence is ignored`() =
        runTest {
            val session = session()
            connection.receive(ServerMessage.PlayerPresence(PlayerColor.WHITE, connected = false, forfeitInMs = 60_000))
            assertEquals(OpponentPresence(), session.state.value.opponent)
        }

    @Test
    fun `a snapshot contains the presence of the opponent`() =
        runTest {
            val session = session()
            val snapshot = ServerMessage.Snapshot(DEFAULT_FEN, emptyList(), opponentConnected = false, opponentForfeitInMs = 5_000)

            connection.receive(snapshot)
            assertEquals(
                (-5).seconds,
                session.state.value.opponent.forfeitAt
                    ?.elapsedNow(),
            )

            connection.receive(snapshot.copy(opponentConnected = null, opponentForfeitInMs = null))
            assertEquals(OpponentPresence(), session.state.value.opponent)
        }

    private fun TestScope.session() =
        MultiplayerGameSession(PlayerColor.WHITE, connection, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), testTimeSource)
}
