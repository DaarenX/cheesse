package xyz.daaren.cheesse.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * The interval of the job is `cheesse.cleanup.interval`.
 *
 * @property lobbyAge how long a lobby may wait for an opponent
 * @property gameAge how long a running game may go without a change
 */
@ConfigurationProperties("cheesse.cleanup")
data class CleanupProperties(
    val lobbyAge: Duration = Duration.ofHours(24),
    val gameAge: Duration = Duration.ofHours(24),
)
