# 3. Context and Scope

Context and scope define the boundaries of the Cheesse system, showing how external actors, companion clients, and infrastructure integrate with the application.

---

## 3.1 Business Context

From a business and domain perspective, Cheesse enables players to either play locally or connect over an IP network to play synchronized multiplayer chess.

```mermaid
graph TD
    PlayerA["Host Player (White / Black / Random)"]
    PlayerB["Joining Player (Opponent)"]
    LocalPlayers["Local Players (Pass-and-Play)"]

    subgraph Cheesse System
        CheesseClient["Cheesse Multiplatform Client (Desktop / Web / Android / iOS)"]
        CheesseServer["Cheesse Reactive Backend Server"]
    end

    LocalPlayers -->|Plays on single device| CheesseClient
    PlayerA -->|1. Creates Lobby via REST| CheesseClient
    CheesseClient -->|2. Requests Game Creation| CheesseServer
    CheesseServer -->|3. Issues joinToken & playerToken| CheesseClient
    PlayerA -.->|4. Shares lobby link or joinToken out-of-band| PlayerB
    PlayerB -->|5. Opens link or enters joinToken| CheesseClient
    CheesseClient -->|6. Requests Join| CheesseServer
    CheesseServer -->|7. Issues playerToken & Assigns Color| CheesseClient
    PlayerA <-->|8. Real-time UCI Moves via WebSocket| CheesseServer
    PlayerB <-->|8. Real-time UCI Moves via WebSocket| CheesseServer
```

### Business Actors and External Interfaces

| Actor / External System | Description | Interaction Form |
|---|---|---|
| **Host Player** | The creator of a multiplayer game lobby. Selects color preference, receives a join token, and waits for an opponent. | Interacts via Cheesse Compose UI on their device. |
| **Guest Player** | The opponent who opens a shared lobby link, or enters the link or join token, to participate in a created match. | Interacts via Cheesse Compose UI on their device. |
| **Local Players** | Two individuals sharing a single physical device in pass-and-play mode. | Interacts via Cheesse Compose UI offline. |
| **Out-of-Band Messenger** | External channels (chat apps, email, QR codes) used by the host to transmit the alphanumeric join token to the guest. | Manual user copy-paste or link sharing. |

---

## 3.2 Technical Context

The technical context details the protocols, ports, data formats, and network channels that cross system boundaries.

```mermaid
graph LR
    subgraph Client Tier
        ClientApp["Cheesse Client (Compose Multiplatform)"]
    end

    subgraph Server Tier
        Backend["Spring Boot WebFlux Server (:server)"]
    end

    subgraph Database Tier
        DB[("PostgreSQL Database")]
    end

    ClientApp -->|HTTP POST /games JSON| Backend
    ClientApp -->|HTTP POST /games/join JSON| Backend
    ClientApp -->|HTTP GET /games/{id} JSON| Backend
    ClientApp <-->|WebSocket ws://:8080/ws/game-session/{id}?playerToken={token}&protocolVersion=2 JSON| Backend
    Backend <-->|R2DBC TCP Port 5432 Reactive SQL| DB
```

### Technical Interface Specifications

#### 1. REST Endpoints (HTTP/1.1 or HTTP/2, JSON)

| Method | URI Path | Request Payload | Response Payload | HTTP Status | Description |
|---|---|---|---|---|---|
| `POST` | `/games` | `{"color": "WHITE" \| "BLACK" \| "RANDOM", "timeControl": {"initialMs": Long, "incrementMs": Long}?}` | `{"gameId": Long, "joinToken": UUID, "playerId": Long, "playerToken": UUID, "color": "WHITE" \| "BLACK", "timeControl": TimeControl?}` | `201 Created` / `400 Bad Request` | Creates a new game session. Allocates join token and host seat. Without `timeControl` the time is unlimited. The initial time has to be 1 to 180 minutes and the increment 0 to 60 seconds. |
| `POST` | `/games/join` | `{"token": "UUID"}` | `{"gameId": Long, "playerId": Long, "playerToken": UUID, "color": "WHITE" \| "BLACK", "timeControl": TimeControl?}` | `200 OK` / `404 Not Found` / `409 Conflict` | Claims the vacant seat in an existing lobby using the join token. |
| `GET` | `/games/{id}` | *None* | `{"id": Long, "fen": String, "pgn": String, "whitePlayerId": Long?, "blackPlayerId": Long?, "status": "WAITING" \| "ACTIVE" \| "FINISHED", "outcome": {"winner": "WHITE" \| "BLACK" \| null, "reason": GameEndReason}?}` | `200 OK` / `404 Not Found` | Queries current game state by ID. |

#### 2. Real-Time Protocol (WebSocket, Port 8080)

- **URI**: `/ws/game-session/{id}?playerToken={playerToken}&protocolVersion=2`
- **Versioning**: A missing `protocolVersion` means version 1. The server never sends version 2 message types to version 1 connections, and clients ignore types they do not know (ADR-010).
- **Authentication**: Validated at connection handshake. The query parameter `playerToken` must match the stored UUID for either the white seat or black seat for `id`. If mismatched or missing, the server closes the session with status `1008 POLICY_VIOLATION`.
- **Heartbeat**: The server pings every client every 20 seconds and closes connections that sent nothing, not even a pong, for 45 seconds.
- **Client to Server Messages (`ClientMessage`)**:
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.Move", "moveUci": "e2e4"}`
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.Resign"}` (version 2): Ends a running game as a loss, on either player's turn. Clients only send it after a `Snapshot`.
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.RequestTakeback"}` (version 2): Asks the opponent to take back the sender's last move. Clients only send it after a `Snapshot`.
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.RespondTakeback", "accept": true}` (version 2): Answers the open request of the opponent.
- **Server to Client Messages (`ServerMessage`)**:
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.GameStart"}`: Broadcast whenever a player connects and both colors are connected.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.Move", "fen": "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1", "startFen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", "movesUci": ["e2e4"], "clock": {"whiteMs": 181500, "blackMs": 180000, "running": "BLACK"}}`: Broadcast after a valid move, carrying the full move history. `clock` is `null` in unlimited games.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.Snapshot", "startFen": "...", "movesUci": ["e2e4"], "outcome": null, "opponentConnected": true, "opponentForfeitInMs": null, "timeControl": {"initialMs": 180000, "incrementMs": 2000}, "clock": {"whiteMs": 180000, "blackMs": 180000, "running": null}}` (version 2): The complete game, always the first message on a connection. Sent again to everyone when the clock starts. `opponentConnected` is `null` unless the game is active. Version 1 connections to a game with moves receive a `Move` with the full history instead.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.GameEnded", "outcome": {"winner": "BLACK", "reason": "CHECKMATE"}}` (version 2): Broadcast when the game finishes, after the final `Move` if a move ended it. `winner` is `null` for a draw.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.PlayerPresence", "color": "BLACK", "connected": false, "forfeitInMs": 60000}` (version 2): Broadcast in an active game when the last connection of a player closes, and with `"connected": true` when the player connects again.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.TakebackRequested", "by": "WHITE"}` (version 2): Broadcast when a player asks for a takeback, and sent to players who connect while the request is open.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.TakebackResolved", "accepted": true}` (version 2): Broadcast when the request is answered, or cancelled by a move, a disconnect or the end of the game. After `"accepted": true`, a `Move` with the shortened history follows.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.Error", "message": "It is not your turn"}`: Unicast reply on illegal action (also `Illegal move: ...`, `Waiting for an opponent to join` and `Game is over: ...`).

#### 3. Lobby Links

```
https://cheesse.daaren.xyz/join#token=<uuid>&server=<url-encoded server URL>
```

- The data is in the fragment, which browsers do not send, so the host of the web client never sees the token.
- The scheme is that of the server, because browsers block insecure requests from a secure page.
- `join.html` forwards to the web client and keeps the fragment. The client removes it from the address after reading it.
- With the Android app installed, the link opens the app instead (intent filter for `/join` in the manifest). Android only does that without asking once the domain is verified, see 7.4.
- A link can name any server. Unless it is the configured one, the client asks before it contacts it.

#### 4. Database Interface (R2DBC, Port 5432)

- **Protocol**: Reactive Relational Database Connectivity (R2DBC) over TCP.
- **Data Store**: PostgreSQL running default schema `cheesse`. Non-blocking queries via Spring Data R2DBC repositories.
