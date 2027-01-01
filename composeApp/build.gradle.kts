import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
}

kotlin {
    android {
        namespace = "xyz.daaren.cheesse.composeApp"
        compileSdk {
            version =
                release(
                    libs.versions.android.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.android.compileSdkMinor
                            .get()
                            .toInt()
                }
        }

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
        androidResources {
            enable = true
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    jvm()

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            commonWebpackConfig {
                devServer?.port = 3000
            }
        }
        binaries.executable()
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.ui.tooling)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(projects.shared)
            implementation(libs.voyager.navigator)
            implementation(libs.voyager.screenmodel)
            implementation(libs.voyager.tabs)
            implementation(libs.voyager.transitions)
            implementation(libs.kodein.di)
            implementation(libs.kodein.di.framework.compose)
            implementation(libs.voyager.kodein)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.androidx.datastore.okio)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.jvm.kotlinx.coroutines.test)
        }
        jvmMain.dependencies {
            implementation(libs.kotlinx.coroutinesSwing)
            implementation(libs.ktor.client.cio)
            implementation(libs.logback)
        }
        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.logback)
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.wasm)
            implementation(libs.logback)
        }
    }
}

compose.desktop {
    application {
        mainClass = "xyz.daaren.cheesse.MainKt"

        buildTypes.release.proguard {
            configurationFiles.from("proguard-rules.pro")
            // The project is open source, and stack traces should stay readable.
            obfuscate = false
        }

        nativeDistributions {
            macOS {
                iconFile.set(file("src/jvmMain/resources/cheesse-icon.icns"))
            }
            windows {
                iconFile.set(file("src/jvmMain/resources/cheesse-icon.ico"))
            }
            linux {
                iconFile.set(file("src/jvmMain/resources/cheesse-icon.png"))
            }
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "xyz.daaren.cheesse"
            packageVersion = "1.0.0"
        }
    }
}
