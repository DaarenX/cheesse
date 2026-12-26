package xyz.daaren.cheesse

import xyz.daaren.cheesse.api.ServerMessage
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test

class GameStartIntegrationTest : ServerIntegrationTest() {
    @Test
    fun `the game starts when the second player connects`() {
        val game = api.startGame()
        val white = connect(game.id, game.white.playerToken)
        white.expect<ServerMessage.Snapshot>()
        white.expectNothing()

        val black = connect(game.id, game.black.playerToken)

        black.expect<ServerMessage.Snapshot>()
        white.expect<ServerMessage.PlayerPresence>()
        listOf(white, black).forEach { it.expect<ServerMessage.GameStart>() }
    }

    @Test
    fun `two connections of the same player do not start the game`() {
        val game = api.startGame()

        val tabs = List(2) { connect(game.id, game.white.playerToken) }

        tabs.forEach {
            it.expect<ServerMessage.Snapshot>()
            it.expectNothing()
        }
    }

    @Test
    fun `players connecting at the same moment start the game once`() {
        repeat(10) {
            val game = api.startGame()

            val sockets = connectAtOnce(game)

            sockets.forEach {
                it.expect<ServerMessage.Snapshot>()
                it.await<ServerMessage.GameStart>()
                it.expectNothing(millis = 50)
            }
        }
    }

    private fun connectAtOnce(game: StartedGame): List<TestSocket> =
        Executors.newFixedThreadPool(2).use { executor ->
            listOf(game.white.playerToken, game.black.playerToken)
                .map { token -> executor.submit(Callable { connect(game.id, token) }) }
                .map { it.get() }
        }
}
