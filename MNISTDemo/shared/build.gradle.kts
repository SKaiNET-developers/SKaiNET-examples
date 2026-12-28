import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

kotlin {
    jvmToolchain(21)

    android {
        namespace = "sk.ai.net.client.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    jvm()

    js {
        browser()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.io.core)
            implementation(libs.kotlinx.coroutines)

            // SKaiNET core
            // api: the training reports (EpochReport, WatchedParameter, TensorHistogram) are part of
            // what the trainer hands to the app.
            api(libs.skainet.lang.core)
            implementation(libs.skainet.lang.models)
            implementation(libs.skainet.lang.dag)

            // SKaiNET compilation
            implementation(libs.skainet.compile.core)
            implementation(libs.skainet.compile.dag)

            // SKaiNET backend
            implementation(libs.skainet.backend.cpu)

            // SKaiNET I/O
            // api: the trainer takes the MNIST data set of this module.
            api(libs.skainet.data.simple)
            // MNISTDataset extends Dataset of this module, which skainet-data-simple does not pass on.
            api(libs.skainet.data.api)
            implementation(libs.skainet.io.core)
            implementation(libs.skainet.io.gguf)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines)
            implementation(libs.kotlinx.coroutines.test)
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
        val file = outDir.get().file("sk/ainet/clean/BuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package sk.ainet.clean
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

// The browser tests are served the MNIST files of the web build: see karma.config.d/mnist-files.js.
tasks.matching { it.name == "wasmJsBrowserTest" || it.name == "jsBrowserTest" }.configureEach {
    dependsOn(":composeApp:fetchMnist")
}
