package xyz.daaren.cheesse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import xyz.daaren.cheesse.api.ClockState
import xyz.daaren.cheesse.api.GameEndReason
import xyz.daaren.cheesse.api.GameOutcome
import xyz.daaren.cheesse.api.PlayerColor
import xyz.daaren.cheesse.api.PlayerColor.BLACK
import xyz.daaren.cheesse.api.PlayerColor.WHITE
import xyz.daaren.cheesse.api.ServerMessage
import xyz.daaren.cheesse.data.ClockReading
import xyz.daaren.cheesse.data.MultiplayerGameSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class ClockReadingTest {
    private val time = TestTimeSource()
    private val connection = FakeGameSessionConnection()

    @Test
    fun `only the running clock counts down and stops at zero`() {
        val reading = ClockReading(ClockState(whiteMs = 60_000, blackMs = 30_000, running = WHITE), time.markNow())

        time += 20.seconds
        assertEquals(40.seconds, reading.remaining(WHITE))
        assertEquals(30.seconds, reading.remaining(BLACK))

        time += 100.seconds
        assertEquals(Duration.ZERO, reading.remaining(WHITE))
    }

    @Test
    fun `clocks that have not started stand still`() {
        val reading = ClockReading(ClockState(whiteMs = 60_000, blackMs = 60_000, running = null), time.markNow())
        time += 20.seconds
        assertEquals(60.seconds, reading.remaining(WHITE))
    }

    @Test
    fun `every message of the server corrects the clock`() =
        runTest {
            val session = session()
            connection.receive(snapshot(ClockState(whiteMs = 60_000, blackMs = 60_000, running = WHITE)))
            testScheduler.advanceTimeBy(10.seconds)
            assertEquals(50.seconds, session.remaining(WHITE))

            connection.receive(move(ClockState(whiteMs = 51_500, blackMs = 60_000, running = BLACK)))
            testScheduler.advanceTimeBy(5.seconds)

            assertEquals(51.5.seconds, session.remaining(WHITE))
            assertEquals(55.seconds, session.remaining(BLACK))
        }

    @Test
    fun `the clock freezes when the game ends`() =
        runTest {
            val session = session()
            connection.receive(snapshot(ClockState(whiteMs = 60_000, blackMs = 60_000, running = WHITE)))
            testScheduler.advanceTimeBy(10.seconds)

            connection.receive(ServerMessage.GameEnded(GameOutcome(BLACK, GameEndReason.RESIGNATION)))
            testScheduler.advanceTimeBy(10.seconds)

            assertEquals(50.seconds, session.remaining(WHITE))
        }

    @Test
    fun `the clock of the loser shows zero after a timeout`() =
        runTest {
            val session = session()
            connection.receive(snapshot(ClockState(whiteMs = 1_000, blackMs = 60_000, running = WHITE)))

            connection.receive(ServerMessage.GameEnded(GameOutcome(BLACK, GameEndReason.TIMEOUT)))

            assertEquals(Duration.ZERO, session.remaining(WHITE))
            assertEquals(60.seconds, session.remaining(BLACK))
        }

    @Test
    fun `reaching zero does not end the game before the server says so`() =
        runTest {
            val session = session()
            connection.receive(snapshot(ClockState(whiteMs = 1_000, blackMs = 60_000, running = WHITE)))
            testScheduler.advanceTimeBy(10.seconds)
            assertNull(session.state.value.outcome)
        }

    @Test
    fun `a server without clocks means unlimited time`() =
        runTest {
            val session = session()
            connection.receive(snapshot(clock = null))
            connection.receive(move(clock = null))
            assertNull(session.state.value.clock)
        }

    private fun MultiplayerGameSession.remaining(color: PlayerColor) = state.value.clock?.remaining(color)

    private fun snapshot(clock: ClockState?) = ServerMessage.Snapshot(DEFAULT_FEN, emptyList(), clock = clock)

    private fun move(clock: ClockState?) = ServerMessage.Move(fen = "", startFen = DEFAULT_FEN, movesUci = listOf("e2e4"), clock = clock)

    private fun TestScope.session() =
        MultiplayerGameSession(WHITE, connection, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), testTimeSource)
}
