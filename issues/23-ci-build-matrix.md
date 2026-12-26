# 23: Use a build matrix for the desktop artifacts

**Type**: build · **Module**: CI · **Depends on**: none (easier after 22)

## Context
`deploy.yml` repeats checkout, JDK, Gradle and desktop JAR steps in the `linux`, `macos` and `windows` jobs.

## Requirements
- [ ] One `desktop` job with a matrix over `ubuntu-latest`, `macos-latest` and `windows-latest` builds and uploads the desktop JAR, with `fail-fast: false`
- [ ] Separate jobs for what exists only once: Gradle build with server JAR, APK and GitHub Pages (Linux), and the iOS app (macOS)
- [ ] All artifacts that are published today still exist, with unique names
- [ ] Only the Pages job has `pages: write` and `id-token: write`
- [ ] Pages is still only deployed after a successful `./gradlew build`

## Out of scope
`pr-check.yml`, because its jobs do different things, and publishing GitHub releases.

## Note
The failed deployment of 2026-11-23 was caused by missing macOS runners at GitHub, not by the workflow.

## Done when
`actionlint` reports no errors. The workflow only runs on `main`, so the result can only be checked after the merge: compare the artifact list with that of an earlier run and open the web client.
