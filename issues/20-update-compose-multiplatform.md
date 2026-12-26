# 20: Update Compose Multiplatform

**Type**: maintenance · **Module**: all clients · **Depends on**: none

## Context
The project uses 1.10.3. An earlier attempt to move to 1.11.0 failed in the Xcode build, and the error was not recorded. On 2026-12-26 the latest stable version was 1.13.0, so skip 1.11 and go to the current stable release.

## Requirements
- [x] Update `composeMultiplatform` in `gradle/libs.versions.toml` to the latest **stable** version
- [x] Update only what the new version needs, checking the release notes: `material3`, `androidx-lifecycle`, `composeHotReload`, Kotlin. Check compatibility of Voyager and Kodein.
- [x] `./gradlew build` passes
- [ ] The iOS `xcodebuild` command from `pr-check.yml` passes in CI
- [x] Fix new deprecation warnings that the update causes

## Approach
1. Read the release notes of every minor version in between, especially minimum Xcode, Kotlin and iOS versions.
2. Update and get `./gradlew build` green.
3. The Xcode build needs macOS. Without a Mac, open a pull request and use the `build-ios` job. Record the exact error if it fails.
4. If the current version cannot work, use the newest one that does, and document the error and the reason in this file.

## Manual check
Start desktop and web: play a local game with animations, a promotion and a dialog, in both themes. Check whether the bug from issue 11 behaves differently and note the result there.

## Out of scope
Unrelated dependency or Gradle updates.

## Status
Updated to 1.13.0. It needs Kotlin 2.4.20 or later and `compileSdk` 37.1. `material3`, `lifecycle` and `composeHotReload` were updated to the matching versions. Voyager and Kodein work unchanged.

- Kotlin 2.4.21 comes with webpack 5.108.1, whose bundle contains a bare `import.meta`, so the web client did not load. The root build script pins webpack 5.114.4.
- Spring's dependency management forced Kotlin 2.4 on ktlint in `:server`, which broke it. The ktlint configurations are exempt now.
- `compose.desktop.currentOs` is deprecated and was removed.
- Android Gradle plugin 9.2.0 warns that it was only tested up to `compileSdk` 37.0. Updating it is out of scope.
- The iOS code compiles on Linux, but the Xcode build has not run yet. That needs the `build-ios` job of a pull request.
