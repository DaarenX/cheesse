# Rules for the release build of the desktop app, in addition to the defaults of the Compose Gradle plugin.
# Obfuscation is off (see build.gradle.kts), so rules only have to protect code that ProGuard would remove.

# Optional dependencies of Logback that the app does not use.
-dontwarn jakarta.mail.**
-dontwarn jakarta.servlet.**
-dontwarn org.codehaus.janino.**
-dontwarn org.codehaus.commons.compiler.**
-dontwarn org.tukaani.xz.**

# Kodein refers to a class that is missing from its own artifact. The app does not use this function.
-dontwarn org.kodein.di.compose.RetrievingKt$rememberNamedInstance**

# Kodein reads the generic types of bindings from the signatures of anonymous TypeReference classes.
-keepattributes Signature
-keep class * extends org.kodein.type.TypeReference { *; }

# Found with java.util.ServiceLoader.
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }
-keep class * implements io.ktor.serialization.kotlinx.KotlinxSerializationExtensionProvider { *; }
-keep class * implements org.slf4j.spi.SLF4JServiceProvider { *; }
-keep class * implements ch.qos.logback.classic.spi.Configurator { *; }

# Logback creates its appenders, encoders and converters by name.
-keep class ch.qos.logback.core.** { *; }
-keep class ch.qos.logback.classic.** { *; }

# DataStore stores settings with Protobuf, which accesses the fields of messages by name.
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
