# 25: Sign the iOS app

**Type**: build · **Module**: `iosApp`, CI · **Depends on**: 21 · **Status**: BLOCKED

## Blocked by
A paid Apple Developer Program membership, which does not exist yet. **Do not start** before the maintainer confirms it.

## Context
CI builds an unsigned debug app for the simulator only. `Config.xcconfig` has an empty `TEAM_ID`.

## Requirements once unblocked
- [ ] The maintainer provides the team ID, a distribution certificate and a provisioning profile, or an App Store Connect API key, as repository secrets
- [ ] The maintainer decides between TestFlight and an ad hoc IPA
- [ ] CI archives a release build for devices and exports a signed IPA
- [ ] Pull requests keep building without signing
- [ ] `PRODUCT_BUNDLE_IDENTIFIER` is `xyz.daaren.cheesse.Cheesse$(TEAM_ID)`, so it changes with the team ID. Choose the final identifier before registering it.
- [ ] Certificates are imported into a temporary keychain, which is deleted afterwards

## Follow-up
Universal links for issue 17 become possible with the account. Create a separate issue then.
