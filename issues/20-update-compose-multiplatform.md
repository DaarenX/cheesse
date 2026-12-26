# 20: Update Compose Multiplatform

**Type**: maintenance · **Module**: all clients · **Depends on**: none

## Context
The project uses 1.10.3. An earlier attempt to move to 1.11.0 failed in the Xcode build, and the error was not recorded. On 2026-12-26 the latest stable version was 1.13.0, so skip 1.11 and go to the current stable release.

## Requirements
- [ ] Update `composeMultiplatform` in `gradle/libs.versions.toml` to the latest **stable** version
- [ ] Update only what the new version needs, checking the release notes: `material3`, `androidx-lifecycle`, `composeHotReload`, Kotlin. Check compatibility of Voyager and Kodein.
- [ ] `./gradlew build` passes
- [ ] The iOS `xcodebuild` command from `pr-check.yml` passes in CI
- [ ] Fix new deprecation warnings that the update causes

## Approach
1. Read the release notes of every minor version in between, especially minimum Xcode, Kotlin and iOS versions.
2. Update and get `./gradlew build` green.
3. The Xcode build needs macOS. Without a Mac, open a pull request and use the `build-ios` job. Record the exact error if it fails.
4. If the current version cannot work, use the newest one that does, and document the error and the reason in this file.

## Manual check
Start desktop and web: play a local game with animations, a promotion and a dialog, in both themes. Check whether the bug from issue 11 behaves differently and note the result there.

## Out of scope
Unrelated dependency or Gradle updates.
