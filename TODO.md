# TODO

Each line links to an issue in [`issues/`](issues/) with context, requirements and tests.

## Working on an issue
- Follow [`AGENTS.md`](AGENTS.md). Work on one issue per branch and pull request.
- Check that everything under **Depends on** is done. Do not start issues marked *blocked*.
- The issues describe the code as of 2026-12-26 (`f1a5907`). If the code differs, trust the code and correct the issue.
- Write the listed tests first and watch them fail, then implement.
- Points marked **Decision** were made by the maintainer. Ask before deviating from them.
- An issue is done when all its requirements are met, `./gradlew build` passes and the affected arc42 chapters are updated. Then tick it here in the same pull request.
- Name anything that could not be verified, for example because it needs a Mac.

## Online play
Work through these in order.

- [x] [01: Cover existing server behaviour with tests](issues/01-server-test-coverage.md)
- [x] [02: Persist game status and result](issues/02-persist-game-status.md)
- [x] [03: Make the WebSocket protocol extensible and send a snapshot on connect](issues/03-extensible-websocket-protocol.md) (needs 02)
- [x] [04: Close the WebSocket when leaving a lobby or game](issues/04-close-websocket-on-cancel.md)
- [x] [05: Reconnect the client automatically](issues/05-client-reconnection.md) (needs 03, 04)
- [x] [06: Handle disconnected players: notice, then forfeit](issues/06-disconnect-handling.md) (needs 02, 03, 05)
- [x] [07: Resign an online game](issues/07-resigning.md) (needs 02, 03)
- [x] [08: Time controls: server clock](issues/08-time-control-server.md) (needs 02, 03)
- [x] [09: Time controls: selection and clock display](issues/09-time-control-client.md) (needs 08)
- [x] [10: Delete abandoned lobbies and games](issues/10-game-cleanup.md) (needs 02)

## Board and history
- [ ] [11: Fix pieces getting stuck after a trackpad drag](issues/11-stuck-piece-after-drag.md) (needs a Mac to verify)
- [x] [12: Make moves by clicking or tapping](issues/12-click-to-move.md)
- [x] [13: Show the move history and browse past positions](issues/13-move-history-view.md)
- [x] [14: Take back moves in local games](issues/14-local-takeback.md) (needs 13)
- [x] [15: Request a takeback in online games](issues/15-online-takeback.md) (needs 03, 13)
- [ ] [19: Custom cheese-themed chess pieces](issues/19-custom-piece-icons.md) (design needs approval)

## Settings and sharing
- [x] [16: Persist the server URL with DataStore](issues/16-persist-server-url.md)
- [x] [17: Share a lobby as a link](issues/17-shareable-lobby-link.md) (needs 16)
- [ ] [18: Open lobby links in the Android app](issues/18-android-app-links.md) (app side is done; the rest needs 24)

## Build and release
- [ ] [20: Update Compose Multiplatform](issues/20-update-compose-multiplatform.md) (done except for the Xcode build in CI)
- [ ] [21: App icons for iOS, Windows and Linux](issues/21-app-icons.md) (done except for the Xcode build in CI)
- [x] [22: Ship the minified release JAR](issues/22-release-uber-jar.md)
- [x] [23: Use a build matrix for the desktop artifacts](issues/23-ci-build-matrix.md)
- [ ] [24: Sign the Android APK in CI](issues/24-android-signing.md) (needs keystore and secrets)
- [ ] [25: Sign the iOS app](issues/25-ios-signing.md) (*blocked*: Apple Developer account; needs 21)
- [ ] [26: GitHub banner](issues/26-github-banner.md)

## Dropped
- **Redis for lobby creation**: PostgreSQL with a status column and a cleanup job covers it (02, 10) without another service to host.
