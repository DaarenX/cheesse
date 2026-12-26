package xyz.daaren.cheesse

import org.springframework.test.context.TestPropertySource

/** For tests that wait until a player counts as gone. Tests with these settings share one server. */
@TestPropertySource(
    properties = [
        "cheesse.game.disconnect-grace=1s",
        "cheesse.websocket.ping-interval=200ms",
        "cheesse.websocket.idle-timeout=1500ms",
    ],
)
abstract class ShortTimeoutsIntegrationTest : ServerIntegrationTest() {
    protected companion object {
        const val GRACE_MS = 1000L
    }
}
