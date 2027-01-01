# 17: Share a lobby as a link

**Type**: feature · **Module**: `composeApp` · **Depends on**: 16

## Context
Players copy a raw UUID by hand. The server is configurable, so a link must contain the server as well. The web client is hosted on GitHub Pages at `cheesse.daaren.xyz`.

## Link format
```
https://cheesse.daaren.xyz/join#token=<uuid>&server=<url-encoded server URL>
```
- The data is in the fragment, so the token is not sent to the web host.
- If the server URL starts with `http://`, the link uses `http://` too. Browsers block insecure requests from an `https` page.

## Requirements
Sharing:
- [x] The lobby card offers "Copy link" with short feedback. The raw token stays visible.
- [x] If the server host is `localhost` or a loopback address, say that the link only works on this device

Opening in the browser:
- [x] Opening a link starts the web client and joins the game without further input if its server matches the configured one
- [x] If the server differs, ask first and show the server's address. On confirmation, switch to it and save it. Never contact an unknown server without confirmation.
- [x] Remove the fragment after reading it, so that a reload does not try to join again
- [x] Invalid links, full games and unknown tokens show an understandable error on the home screen

Native apps:
- [x] The join field accepts a pasted link as well as a raw token, with the same server check

## Implementation notes
- Put building and parsing into one pure class in `commonMain` (for example `LobbyInvite`). Only accept `http` and `https` servers.
- GitHub Pages serves `join.html` for `/join`. Add `webMain/resources/join.html` that forwards to `/` and keeps the fragment. A `join/index.html` would break the relative asset paths. The webpack dev server only knows `/join.html`.
- Read `window.location.hash` in `webMain` and pass it to `App` as an optional parameter. Issue 18 uses the same entry point.

## Tests
Round trip of build and parse, special characters in the server URL, raw token, missing parts, other schemes, `http`/`https` choice. `HomeScreenModel`: same server, other server confirmed and declined.

## Docs
arc42 chapters 3 and 6, and technical debt item 3 in chapter 11. Update the README if it describes joining.

## Status
Done. Checked with the production web client and the desktop app. Whether GitHub Pages serves `join.html` for `/join` can only be seen after the deployment.
