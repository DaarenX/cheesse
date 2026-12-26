# 15: Request a takeback in online games

**Type**: feature · **Module**: `shared`, `server`, `composeApp` · **Depends on**: 03, 13

## Requirements
Rules:
- [ ] A player can ask to take back their **own** last move. If the opponent has already replied, both half-moves are removed, otherwise one. It is then the requester's turn.
- [ ] The opponent must accept. Declining changes nothing.
- [ ] At most one request is open per game. Any new move, the end of the game or a disconnect of either player cancels it.
- [ ] Not possible before the requester's first move or after the game has ended
- [ ] In timed games, used time is not returned. The requester's clock runs from the moment of acceptance.

Protocol (version 2):
- [ ] Client: `RequestTakeback`, `RespondTakeback(accept: Boolean)`
- [ ] Server: `TakebackRequested(by: PlayerColor)`, `TakebackResolved(accepted: Boolean)`
- [ ] After acceptance, broadcast a normal `Move` with the shortened history. Clients already replace their whole history with it.
- [ ] If the opponent uses protocol version 1, answer the request with an `Error`

Client:
- [ ] A takeback action in online games, disabled when not allowed or while a request is open
- [ ] The opponent sees a non-blocking prompt with Accept and Decline and can still move, which declines the request
- [ ] The requester sees that the request is pending, and its result

## Implementation notes
- The server must recompute `fen` and `pgn` for the shortened history. Add this to `ChessEngineAdapter`.
- Persist through the locking from issue 02. The open request can stay in memory next to the connections.

## Tests
Server: one and two half-moves, decline, cancel by a move, requester has not moved yet, finished game, answering without a request, answering one's own request, version 1 opponent, clocks (if issue 08 is done). Client: state for requester and opponent.

## Docs
arc42 chapters 3 and 6.
