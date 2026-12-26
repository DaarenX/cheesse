# 24: Sign the Android APK in CI

**Type**: build · **Module**: `androidApp`, CI · **Depends on**: none · **Needs the maintainer**: keystore and secrets

## Context
CI uploads `androidApp-release-unsigned.apk`, which Android refuses to install. **Decision**: signed APK as a CI artifact, no Play Store.

## Requirements
- [ ] `androidApp/build.gradle.kts` signs the release build when these environment variables are set: `ANDROID_KEYSTORE_FILE`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`
- [ ] Without them, the build works as before and produces an unsigned APK, so pull requests, forks and local builds are not affected
- [ ] `deploy.yml` restores the keystore from the secret `ANDROID_KEYSTORE_BASE64` into a temporary file and uploads the signed APK. It fails with a clear message if the secrets are missing.
- [ ] Keystore files are in `.gitignore`. No key material or password appears in the repository or in logs.
- [ ] The README or arc42 chapter 7 explains the setup

## Maintainer steps (the agent must not do these)
1. Create the keystore with `keytool` and **back it up**. Without it, installed apps can never be updated.
2. Add the four repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.

The agent provides the exact commands and waits before relying on the secrets.

## Implementation notes
The configuration cache is enabled, so read the variables through `providers.environmentVariable`. The APK is named `androidApp-release.apk` once signed; adjust the upload path.

## Done when
Tested locally with a throwaway keystore outside the repository: `apksigner verify --print-certs` succeeds, and a build without the variables still works. After the merge, the CI artifact installs on a device.
