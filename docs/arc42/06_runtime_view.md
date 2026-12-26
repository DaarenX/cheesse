# 6. Runtime View

The runtime view explains the dynamic behavior and interactions between Cheesse's building blocks during primary operating scenarios.

---

## 6.1 Scenario 1: Game Creation & Lobby Waiting

This scenario illustrates how a host player initiates a multiplayer game, obtains credentials, and establishes a WebSocket connection while waiting for an opponent.

```mermaid
sequenceDiagram
    autonumber
    actor Host as Host Player
    participant UI as HomeScreen UI
    participant Model as HomeScreenModel
    participant Service as ChessServerService
    participant Backend as GameController (:server)
    participant GS as GameService
    participant Repo as GameRepository
    participant DB as PostgreSQL
    participant WSHandler as GameSessionWebSocketHandler

    Host->>UI: Clicks "New Game", selects Color
    UI->>Model: createGame(colorPreference)
    Model->>Service: createGame(colorPreference)
    Service->>Backend: POST /games {"color": "..."}
    Backend->>GS: createGame(colorPreference)
    GS->>Repo: save(GameEntity(joinToken, white/black player))
    Repo->>DB: INSERT INTO games ...
    DB-->>Repo: Saved Game ID
    Repo-->>GS: Saved Game
    GS-->>Backend: CreatedGame(gameId, joinToken, playerId, playerToken, color)
    Backend-->>Service: 201 Created (CreateGameResponse)
    Service-->>Model: CreateGameResponse
    Model->>Service: connectToGameSession(gameId, playerToken)
    Service->>WSHandler: WebSocket Connect /ws/game-session/{id}?playerToken={token}&protocolVersion=2
    WSHandler->>GS: authenticateParticipant(gameId, playerToken)
    GS-->>WSHandler: AuthenticatedParticipant
    WSHandler->>WSHandler: Register connection
    WSHandler-->>Service: ServerMessage.Snapshot (no moves yet)
    Model->>UI: Update HomeUiState(waitingLobby = WaitingLobby(invite))
    UI-->>Host: Shows the join token and "Copy link"
```

---

## 6.2 Scenario 2: Opponent Joins & Match Starts

This scenario demonstrates the joining flow, mutual WebSocket presence detection, and game start event broadcast.

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Opponent
    participant GuestUI as Guest HomeScreen UI
    participant GuestModel as Guest HomeScreenModel
    participant GuestService as Guest ChessServerService
    participant Backend as GameController (:server)
    participant GS as GameService
    participant Repo as GameRepository
    participant DB as PostgreSQL
    participant WSHandler as GameSessionWebSocketHandler
    participant HostService as Host ChessServerService

    Guest->>GuestUI: Opens the lobby link, or enters link or joinToken
    GuestUI->>GuestModel: joinGame(input)
    opt The link names another server than the configured one
        GuestModel-->>Guest: "Switch server?"
        Guest->>GuestModel: answerUnknownServer(join = true)
        GuestModel->>GuestService: updateBaseUrl(server), which also saves it
    end
    GuestModel->>GuestService: joinGame(token)
    GuestService->>Backend: POST /games/join {"token": "..."}
    Backend->>GS: joinGame(token)
    GS->>Repo: assignWhitePlayer(...) or assignBlackPlayer(...)
    Repo->>DB: UPDATE games SET ... WHERE id = :id AND ..._id IS NULL
    DB-->>Repo: 1 row affected
    GS-->>Backend: JoinedGame(gameId, playerId, playerToken, color)
    Backend-->>GuestService: 200 OK (JoinGameResponse)
    GuestService-->>GuestModel: JoinGameResponse
    GuestModel->>GuestService: connectToGameSession(gameId, playerToken)
    GuestService->>WSHandler: WebSocket Connect /ws/game-session/{id}?playerToken={token}&protocolVersion=2
    WSHandler->>WSHandler: Register Guest connection
    WSHandler-->>GuestService: ServerMessage.Snapshot
    Note over WSHandler: Both colors are connected
    WSHandler-->>HostService: WebSocket Broadcast: ServerMessage.GameStart
    WSHandler-->>GuestService: WebSocket Broadcast: ServerMessage.GameStart
    HostService-->>GuestModel: gameStartEvents.emit(MultiplayerGameSession)
    GuestService-->>GuestModel: gameStartEvents.emit(MultiplayerGameSession)
    Note over GuestUI,Host: Both clients automatically push GameScreen(session)
```

- An unknown server is never contacted before the player agrees. Declining changes nothing.
- A link that is opened during a game waits. The player is asked whether to leave the game, and declining discards the link.
- An unknown token (`404`), a full game (`409`) and an invalid link are explained on the home screen.

---

## 6.3 Scenario 3: Real-Time Move Execution & Validation

This scenario details how a player makes a move on the board, how the server verifies it authoritatively, and how the new state is propagated.

```mermaid
sequenceDiagram
    autonumber
    actor Player as White Player
    participant UI as GameScreen UI
    participant Model as GameScreenModel
    participant Session as MultiplayerGameSession
    participant WSHandler as GameSessionWebSocketHandler
    participant GS as GamePlayService
    participant Engine as ChessEngineAdapter
    participant Repo as GameStore
    participant OpponentSession as Opponent MultiplayerGameSession

    Player->>UI: Drags the pawn from e2 to e4, or clicks both squares
    UI->>Model: makeMove("e2e4")
    Model->>Session: sendMove("e2e4")
    Session->>WSHandler: ClientMessage.Move("e2e4")
    WSHandler->>GS: executeMove(participant, "e2e4")
    GS->>Repo: update(gameId)
    Repo-->>GS: Current Game (status, FEN, history)
    Note over GS: Rejects the move if the game is WAITING or FINISHED
    GS->>Engine: activePlayerColor(fen)
    Note over GS,Engine: Checks if active color matches WHITE
    GS->>Engine: applyMove(history, "e2e4")
    Note over GS,Engine: Replays history, rejects with GameOver if the game already ended
    Engine-->>GS: ChessMoveResult.Success(newHistory, newFen, newPgn)
    GS->>Repo: GameChange(Success, updated game)
    Note over Repo: Saves with a version check. On a conflict it reloads and evaluates the move again
    Repo-->>GS: PlayerActionResult.Success
    GS-->>WSHandler: PlayerActionResult.Success(savedGame)
    WSHandler-->>Session: WebSocket Broadcast: ServerMessage.Move(newFen, startFen, movesUci)
    WSHandler-->>OpponentSession: WebSocket Broadcast: ServerMessage.Move(newFen, startFen, movesUci)
    Session->>Model: state emits the confirmed history
    OpponentSession->>Model: state emits the confirmed history
    Note over WSHandler: If the move finished the game, ServerMessage.GameEnded(outcome) follows
    Model->>UI: Renders updated piece positions, highlights, and flips turn
```

---

## 6.4 Scenario 4: Connection Loss & Automatic Reconnect

The connection drops while a game is running, for example because the server restarts or the network changes.

```mermaid
sequenceDiagram
    autonumber
    actor Player
    participant UI as GameScreen / LobbyCard
    participant Session as MultiplayerGameSession
    participant Conn as ReconnectingGameConnection
    participant WSHandler as GameSessionWebSocketHandler

    Conn--xWSHandler: Socket closes unexpectedly
    Conn->>Session: state = Reconnecting
    Session->>UI: "Reconnecting…", the board accepts no moves
    loop 1 s, 2 s, 4 s, 8 s, then every 10 s, each up to 25 % shorter
        Conn->>WSHandler: Connect with the same playerToken
    end
    WSHandler-->>Conn: ServerMessage.Snapshot
    Conn->>Session: state = Connected, Snapshot
    Session->>UI: The snapshot replaces the local history
    Note over Conn,WSHandler: If the server closes with 1008, the state becomes Closed(REJECTED).<br/>There is no further attempt and the player is led back to the menu
```

- If the **first** attempt fails, creating or joining the game fails with an error instead of retrying.
- Moves made without a connection are not queued. An optimistic move that never reached the server disappears with the `Snapshot`.
- `close()` (leaving the lobby or the game) ends the retries.

---

## 6.5 Scenario 5: Opponent Disconnects

```mermaid
sequenceDiagram
    autonumber
    participant Gone as Black (client)
    participant WS as WebSocket handler
    participant Presence as PlayerPresenceMonitor
    participant Timers as GameTimers
    participant GPS as GamePlayService
    participant White as White (client)

    Gone--xWS: Last connection closes, or is silent for 45 s
    WS->>Presence: playerDisconnected(game, BLACK)
    Presence->>Timers: start(BLACK_FORFEIT, 60 s)
    Presence-->>White: PlayerPresence(BLACK, connected = false, forfeitInMs)
    Note over White: "Disconnected · 1:00" counts down
    alt Black returns in time
        Gone->>WS: Connect
        WS->>Presence: playerConnects(game, BLACK)
        Presence->>Timers: cancel(BLACK_FORFEIT)
        Presence-->>White: PlayerPresence(BLACK, connected = true)
    else The grace period ends
        Timers->>Presence: forfeit(BLACK)
        Presence->>GPS: abandon(gameId, BLACK)
        GPS-->>Presence: White wins by ABANDONMENT
        Presence-->>White: GameEnded(outcome)
    end
```

- If the opponent is also gone when the grace period ends, nobody wins and the game stays `ACTIVE`.
- A player with several open tabs is only disconnected when the last one closes.
- If the game ends in another way, its timers are cancelled. A server restart forgets them.

---

## 6.6 Scenario 6: Resignation

```mermaid
sequenceDiagram
    autonumber
    actor Player as White Player
    participant UI as GameScreen UI
    participant Session as MultiplayerGameSession
    participant Coord as GameSessionCoordinator
    participant GPS as GamePlayService
    participant Opponent as Opponent MultiplayerGameSession

    Player->>UI: Flag button, back arrow or Android back gesture
    UI-->>Player: "Resign this game?"
    Player->>UI: Resign
    UI->>Session: resign()
    Session->>Coord: ClientMessage.Resign
    Coord->>GPS: resign(participant)
    GPS-->>Coord: GameEnded(Black wins by RESIGNATION)
    Coord-->>Session: ServerMessage.GameEnded(outcome)
    Coord-->>Opponent: ServerMessage.GameEnded(outcome)
```

- The client does not end the game itself. It waits for `GameEnded`.
- Without a connection, or on a server without protocol version 2, the dialog offers to leave the game instead.
- In a `WAITING` or `FINISHED` game the sender receives an `Error` and nothing changes.

---

## 6.7 Scenario 7: Clock of a Timed Game

```mermaid
sequenceDiagram
    autonumber
    participant White as White (client)
    participant Coord as GameSessionCoordinator
    participant Clocks as GameClockMonitor
    participant Timers as GameTimers
    participant GPS as GamePlayService
    participant Black as Black (client)

    Black->>Coord: Connects, both players are there for the first time
    Coord->>Clocks: start(game)
    Clocks->>GPS: startClock(gameId) saves turn_started_at
    Clocks->>Timers: start(CLOCK, White's remaining time)
    Coord-->>White: Snapshot(clock.running = WHITE), GameStart
    Coord-->>Black: Snapshot(clock.running = WHITE), GameStart
    White->>Coord: ClientMessage.Move
    Coord->>GPS: executeMove deducts the used time and adds the increment
    Coord->>Clocks: watch(game)
    Clocks->>Timers: start(CLOCK, Black's remaining time)
    Coord-->>White: Move(clock.running = BLACK)
    Coord-->>Black: Move(clock.running = BLACK)
    Note over Black: Does not move in time
    Timers->>Clocks: check(game)
    Clocks->>GPS: settle(gameId)
    GPS-->>Clocks: White wins on TIMEOUT
    Clocks-->>White: GameEnded(outcome)
    Clocks-->>Black: GameEnded(outcome)
```

- If the player with time left only has a king, the timeout is a draw.
- Clocks keep running while a player is disconnected.
- Between two messages the clients count down themselves. At 0:00 they wait for `GameEnded`.
- Timers are lost when the server restarts. The next connect checks the saved clock and either ends the game or starts the timer again.

---

## 6.8 Scenario 8: Takeback in an Online Game

```mermaid
sequenceDiagram
    autonumber
    participant White as White (client)
    participant Coord as GameSessionCoordinator
    participant Neg as TakebackNegotiator
    participant GPS as GamePlayService
    participant Black as Black (client)

    White->>Coord: ClientMessage.RequestTakeback
    Coord->>Neg: request(connection)
    Neg->>GPS: takebackObstacle(participant)
    GPS-->>Neg: None, White has a move to take back
    Neg-->>White: TakebackRequested(by = WHITE)
    Neg-->>Black: TakebackRequested(by = WHITE)
    Note over Black: "Allow takeback?" next to the board, which stays usable
    alt Black accepts
        Black->>Coord: ClientMessage.RespondTakeback(accept = true)
        Coord->>Neg: respond(connection, accept)
        Neg->>GPS: takeBack(gameId, WHITE)
        Neg-->>White: TakebackResolved(accepted = true)
        Neg-->>Black: TakebackResolved(accepted = true)
        Coord-->>White: Move with the shortened history
        Coord-->>Black: Move with the shortened history
    else Black declines
        Black->>Coord: ClientMessage.RespondTakeback(accept = false)
        Neg-->>White: TakebackResolved(accepted = false)
        Neg-->>Black: TakebackResolved(accepted = false)
    end
```

- If the opponent has already answered the move, both half-moves are removed. It is always the requester's turn afterwards.
- A new move, a disconnect of either player and the end of the game cancel the request with `TakebackResolved(accepted = false)`.
- The request is answered with `Error` if the requester has not moved yet, if a request is already open, or if the opponent is not connected or uses protocol version 1.
- Used time is not returned. The clock of the requester runs from the moment of acceptance.

---

## 6.9 Scenario 9: Local Pass-and-Play Gameplay

For local offline gameplay, no network activity occurs:

1. User clicks **"New local Game"** on `HomeScreen`.
2. `HomeScreenModel.createLocalGame()` instantiates an `OfflineGameSession`.
3. `OfflineGameSession` is initialized with an empty `ChessGameHistory` (standard opening FEN, no moves) and delegates move evaluation to `ChessEngineAdapter`.
4. When either player moves:
   - `GameScreenModel.makeMove(moveUci)` invokes `OfflineGameSession.sendMove(moveUci)`.
   - `OfflineGameSession.isTurnAllowed(color)` returns `true` regardless of turn color.
   - `chessEngineAdapter.applyMove(currentHistory, moveUci)` evaluates legality locally.
   - On success, the new `GameSessionState` triggers recomposition on `GameScreen`.
5. The undo button removes the last half-move from the history (`OfflineGameSession.undo()`), also after the end of the game. Position, captured pieces, result and repetition count follow from replaying the rest.
