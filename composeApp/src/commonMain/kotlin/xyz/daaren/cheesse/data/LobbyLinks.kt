package xyz.daaren.cheesse.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Holds a lobby link that was opened outside of the app until the player can use it. Only the latest one counts. */
class LobbyLinks {
    private val _pending = MutableStateFlow<String?>(null)
    val pending = _pending.asStateFlow()

    fun open(link: String) {
        _pending.value = link
    }

    fun discard() {
        _pending.value = null
    }
}
