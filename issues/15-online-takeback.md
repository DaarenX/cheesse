# 15: Request a takeback in online games

**Type**: feature · **Module**: `shared`, `server`, `composeApp` · **Depends on**: 03, 13

## Requirements
Rules:
- [x] A player can ask to take back their **own** last move. If the opponent has already replied, both half-moves are removed, otherwise one. It is then the requester's turn.
- [x] The opponent must accept. Declining changes nothing.
- [x] At most one request is open per game. Any new move, the end of the game or a disconnect of either player cancels it.
- [x] Not possible before the requester's first move or after the game has ended
- [x] In timed games, used time is not returned. The requester's clock runs from the moment of acceptance.

Protocol (version 2):
- [x] Client: `RequestTakeback`, `RespondTakeback(accept: Boolean)`
- [x] Server: `TakebackRequested(by: PlayerColor)`, `TakebackResolved(accepted: Boolean)`
- [x] After acceptance, broadcast a normal `Move` with the shortened history. Clients already replace their whole history with it.
- [x] If the opponent uses protocol version 1, answer the request with an `Error`

Client:
- [x] A takeback action in online games, disabled when not allowed or while a request is open
- [x] The opponent sees a non-blocking prompt with Accept and Decline and can still move, which declines the request
- [x] The requester sees that the request is pending, and its result

## Implementation notes
- The server must recompute `fen` and `pgn` for the shortened history. Add this to `ChessEngineAdapter`.
- Persist through the locking from issue 02. The open request can stay in memory next to the connections.

## Tests
Server: one and two half-moves, decline, cancel by a move, requester has not moved yet, finished game, answering without a request, answering one's own request, version 1 opponent, clocks (if issue 08 is done). Client: state for requester and opponent.

## Docs
arc42 chapters 3 and 6.

## Status
Done. Clients and servers built between `8dbd79a` and this change also call themselves version 2, but do not know takebacks: such a client ignores the request, and such a server closes the connection when it receives one. The client then reconnects.
