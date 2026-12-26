# 18: Open lobby links in the Android app

**Type**: feature · **Module**: `androidApp`, `composeApp` · **Depends on**: 17, 24

## Requirements
- [ ] With the app installed, a lobby link from issue 17 opens the app and goes through the same join flow, including the server check
- [ ] Works when the app is closed and when it is already running
- [ ] Rotating the device or returning to the app does not trigger the join again
- [ ] Other pages of the website still open in the browser
- [ ] A link opened during a running game does not end that game silently

## Implementation notes
- Add an intent filter with `autoVerify` for `cheesse.daaren.xyz`, limited to the path `/join`, for `https` and `http`. Handle `onCreate` and `onNewIntent` in `MainActivity` (`launchMode="singleTop"`).
- Verification needs `https://cheesse.daaren.xyz/.well-known/assetlinks.json` with the package `xyz.daaren.cheesse` and the SHA-256 fingerprint of the release key from issue 24. Put it in `webMain/resources/.well-known/`.
- **Pitfall**: `actions/upload-pages-artifact@v5` drops dotfiles by default. Set `include-hidden-files: true` in `deploy.yml`.

## Out of scope
iOS. It needs a paid Apple account, see issue 25. On iOS, links open the web client.

## Done when
After a deployment, `curl` returns the `assetlinks.json`, and `adb shell pm get-app-links xyz.daaren.cheesse` shows the domain as `verified` for an APK signed with the release key.
