package xyz.daaren.cheesse

const val SERVER_PORT = 8080
const val DEFAULT_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/**
 * Version of the WebSocket protocol. Clients announce it with [PROTOCOL_VERSION_PARAMETER]; a missing
 * value means version 1. The server never sends a message type that the client's version does not know.
 */
const val PROTOCOL_VERSION = 2
const val PROTOCOL_VERSION_PARAMETER = "protocolVersion"
