# 18: Open lobby links in the Android app

**Type**: feature · **Module**: `androidApp`, `composeApp` · **Depends on**: 17, 24

## Requirements
- [ ] With the app installed, a lobby link from issue 17 opens the app and goes through the same join flow, including the server check
- [x] Works when the app is closed and when it is already running
- [x] Rotating the device or returning to the app does not trigger the join again
- [x] Other pages of the website still open in the browser
- [x] A link opened during a running game does not end that game silently

## Implementation notes
- Add an intent filter with `autoVerify` for `cheesse.daaren.xyz`, limited to the path `/join`, for `https` and `http`. Handle `onCreate` and `onNewIntent` in `MainActivity` (`launchMode="singleTop"`).
- Verification needs `https://cheesse.daaren.xyz/.well-known/assetlinks.json` with the package `xyz.daaren.cheesse` and the SHA-256 fingerprint of the release key from issue 24. Put it in `webMain/resources/.well-known/`.
- **Pitfall**: `actions/upload-pages-artifact@v5` drops dotfiles by default. Set `include-hidden-files: true` in `deploy.yml`.

## Out of scope
iOS. It needs a paid Apple account, see issue 25. On iOS, links open the web client.

## Done when
After a deployment, `curl` returns the `assetlinks.json`, and `adb shell pm get-app-links xyz.daaren.cheesse` shows the domain as `verified` for an APK signed with the release key.

## Status
The app side is done and was checked on an emulator (Android 17): opening a link cold and while running, rotating, returning, and opening a link during a game.

Still open, because it needs the release key from issue 24:
- [ ] Add `composeApp/src/webMain/resources/.well-known/assetlinks.json` with its fingerprint. `deploy.yml` already publishes hidden files.
- [ ] Check with `curl` and `adb shell pm get-app-links` as described above.

Until then, Android opens the links in the browser, unless the user allows them for the app.
