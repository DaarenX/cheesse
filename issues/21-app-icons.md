# 21: App icons for iOS, Windows and Linux

**Type**: design · **Module**: `iosApp`, `composeApp` · **Depends on**: none

## Current state
| Platform | State |
|---|---|
| iOS | Still the blue Compose template icon (`app-icon-1024.png`) |
| Windows | No icon in `nativeDistributions` |
| Linux | No icon in `nativeDistributions` |
| macOS, Android, web | Done |

The window icon is already set in `jvmMain/.../Main.kt` for all desktop systems. The Windows and Linux icons only affect the installers (MSI, DEB), which CI does not build at the moment.

## Requirements
- [ ] iOS: replace `app-icon-1024.png` with the Cheesse logo, 1024×1024, square corners, **no transparency**
- [ ] Windows: `.ico` with 16, 32, 48, 64, 128 and 256 px, configured through `windows { iconFile }`
- [ ] Linux: 512×512 `.png`, configured through `linux { iconFile }`
- [ ] All icons are generated from `composeApp/src/webMain/resources/favicon.svg`

## Implementation notes
- Place the desktop files next to `src/jvmMain/resources/cheesse-icon.icns`.
- `rsvg-convert` and ImageMagick (`magick`) are enough. The SVG has rounded corners, so for iOS fill the full square with its background color `rgb(220,232,200)`.
- The empty dark and tinted entries in the iOS `Contents.json` can stay.

## Done when
`magick identify` shows the required sizes and, for iOS, no alpha channel. The iOS CI build passes. On Linux, `./gradlew :composeApp:packageDeb` contains the icon. State that the Windows icon was not checked on Windows if that is the case.
