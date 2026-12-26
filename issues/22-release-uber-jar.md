# 22: Ship the minified release JAR

**Type**: build · **Module**: `composeApp`, CI · **Depends on**: none

## Context
CI publishes `packageUberJarForCurrentOS`. The release variant runs ProGuard and is smaller, but fails at the moment. Observed on 2026-12-26 with `./gradlew :composeApp:packageReleaseUberJarForCurrentOS`:

```
Warning: there were 159 unresolved references to classes or interfaces.
java.io.IOException: Please correct the above warnings first.
> Task :composeApp:proguardReleaseJars FAILED
```
Almost all of them are optional Logback dependencies (`jakarta.servlet`, `jakarta.mail`, `org.codehaus.janino`, `org.tukaani.xz`). Three come from `org.kodein.di.compose.RetrievingKt$rememberNamedInstance`.

## Requirements
- [ ] Add a ProGuard rules file and configure it in `compose.desktop.application.buildTypes.release.proguard`
- [ ] Use targeted `-dontwarn` rules per missing package. No global `-dontwarn` or `-ignorewarnings`.
- [ ] Turn obfuscation off: the project is open source, and stack traces should stay readable
- [ ] `deploy.yml` builds and uploads the release JAR on all three systems
- [ ] Update the command in `AGENTS.md`, arc42 chapter 7 and other mentions

## Implementation notes
A successful build proves little, because reflection and service loading only fail at runtime. Check at least:
- Kodein (needs generic signatures), `kotlinx.serialization` serializers of the `shared` API
- Ktor's CIO engine (service loader), Logback, coroutines' Swing dispatcher

## Done when
The release JAR starts with `java -jar`, and a complete run works against a local server: settings, local game, online game between two clients with moves in both directions. Report both JAR sizes. If ProGuard saves little or stays unreliable, say so instead of forcing it.
