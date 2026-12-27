import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    // Android app entry point (MainActivity, manifest, launcher icons) lives in :androidApp —
    // AGP 9 no longer allows 'com.android.application' directly in a KMP module. This module is
    // now a plain KMP library on the Android axis; :androidApp depends on it for App().
    // Platform.android.kt's expect/actual stays here since it's platform logic, not entry-point.
    android {
        namespace = "sk.ainet.samples.tinytransformer.library"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    jvm("desktop")

    js {
        browser()
        binaries.executable()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets {
        val desktopMain by getting

        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutines.core)
            implementation("sk.ainet.ui:skainet-ui")

            implementation(project.dependencies.platform(libs.skainet.bom))
            implementation(libs.skainet.lang.core)
            implementation(libs.skainet.lang.models)
            implementation(libs.skainet.compile.core)
            implementation(libs.skainet.compile.dag)
            implementation(libs.skainet.backend.cpu)

            implementation(projects.shared)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
        }
    }
}

compose.desktop {
    application {
        mainClass = "sk.ainet.samples.kmp.tinytransformer.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "sk.ainet.samples.kmp.tinytransformer"
            packageVersion = "1.0.0"
        }
    }
}

// The engine version the UI shows ("Powered by SKaiNET …"), taken from the version catalog at
// build time so a dependency bump can never leave a stale number behind.
val generateBuildInfo by tasks.registering {
    val skainetVersion = versionCatalogs.named("libs").findVersion("skainet").get().requiredVersion
    val outDir = layout.buildDirectory.dir("generated/buildInfo/kotlin")
    inputs.property("skainetVersion", skainetVersion)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("sk/ainet/samples/kmp/tinytransformer/BuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package sk.ainet.samples.kmp.tinytransformer
            |
            |/** Generated from `skainet` in gradle/libs.versions.toml by generateBuildInfo; do not edit. */
            |object BuildInfo {
            |    const val SKAINET_VERSION: String = "$skainetVersion"
            |}
            |""".trimMargin(),
        )
    }
}
kotlin.sourceSets.getByName("commonMain").kotlin.srcDir(generateBuildInfo)
