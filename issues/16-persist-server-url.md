# 16: Persist the server URL with DataStore

**Type**: feature · **Module**: `composeApp`, `androidApp` · **Depends on**: none

## Context
`ChessServerServiceImpl` keeps the URL in memory, so it resets to `http://127.0.0.1:8080` on every start.

## Requirements
- [x] The saved URL survives a restart on Android, iOS, desktop and web
- [x] Without a saved value, `http://127.0.0.1:8080` stays the default
- [x] The first network request after startup uses the saved URL, not the default
- [x] Only `http://` and `https://` URLs with a host can be saved. Otherwise the settings screen shows an error at the field.
- [x] Unreadable stored data falls back to the default instead of crashing

## Implementation notes
- Use `androidx.datastore:datastore-preferences-core` through the version catalog. Version 1.3.0 is published for all targets of this project, including `wasm-js`.
- **Web pitfall**: `PreferenceDataStoreFactory.createWithPath` uses `sessionStorage` there, which is lost when the tab closes. On web, create the store with `WebLocalStorage(PreferencesSerializer, name)` from `datastore-core-okio` and pass it to `PreferenceDataStoreFactory.create(storage = …)`.
- Hide DataStore behind a small `SettingsRepository` interface in `commonMain`, and provide the platform storage per source set. Android needs a `Context` for the file path; desktop should use the usual per-user configuration directory of each OS.
- Create exactly one DataStore per file (Kodein singleton).
- `updateBaseUrl` closes the shared `HttpClient`, which also kills the socket of an open lobby. Do not call it when the URL has not changed.

## Tests
Repository with an in-memory or temporary store: default, save and reload, invalid data. URL validation. `SettingsViewModel` rejects invalid input.

Manual: save a URL, close the web tab **completely**, reopen it and check the value. Do the same with the desktop app.

## Docs
arc42 chapter 5 already claims that the URL is persisted. Describe the mechanism there and in chapter 8.

## Status
Done. Checked with restarts of the desktop app, the Android app and the web client (tab closed). iOS compiles, but was not run because that needs a Mac.
