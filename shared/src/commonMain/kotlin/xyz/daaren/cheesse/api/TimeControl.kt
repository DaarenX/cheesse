package xyz.daaren.cheesse.api

import kotlinx.serialization.Serializable

/** Every player starts with [initialMs] and gains [incrementMs] with each move. */
@Serializable
data class TimeControl(
    val initialMs: Long,
    val incrementMs: Long,
)

/** The remaining times at the moment the message was sent. The clock of [running] counts down, unless that is null. */
@Serializable
data class ClockState(
    val whiteMs: Long,
    val blackMs: Long,
    val running: PlayerColor?,
)
