import java.net.URI
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(21)

    // Android app entry point (both MainActivity variants, manifest, launcher icons/assets)
    // lives in :androidApp — AGP 9 no longer allows 'com.android.application' directly in a KMP
    // module. This module is now a plain KMP library on the Android axis; :androidApp depends on
    // it for App() and the shared UI.
    android {
        namespace = "sk.ainet.app.sample.mnist.library"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }

    jvm("desktop")

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            val rootDirPath = project.rootDir.path
            val projectDirPath = project.projectDir.path
            commonWebpackConfig {
                outputFileName = "composeApp.js"
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    static = (static ?: mutableListOf()).apply {
                        // Serve sources to debug inside browser
                        add(rootDirPath)
                        add(projectDirPath)
                    }
                }
            }
        }
        binaries.executable()
    }

    sourceSets {
        val desktopMain by getting

        commonMain.dependencies {

            implementation(compose.runtime)
            implementation(compose.foundation)
            // Material Design 3
            implementation(compose.material3)
            // Keep Material Design 2 for backward compatibility during migration
            implementation(compose.material)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(projects.shared)

            implementation(libs.kotlinx.io.core)
            implementation("sk.ainet.ui:skainet-ui")

        }
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
            // JVM-optimized SKaiNET backend
            implementation(libs.skainet.backend.cpu.jvm)
        }
        val desktopTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
            }
        }
    }
}

// androidApp now lives in a separate module and needs to reach the generated Res
// accessor (used by MainActivity) — default visibility is internal to this module.
compose.resources {
    publicResClass = true
}

compose.desktop {
    application {
        mainClass = "sk.ai.net.samples.kmp.mnist.demo.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "sk.ai.net.samples.kmp.mnist.demo"
            packageVersion = "1.0.0"
        }
    }
}

// MNIST for the web app. A page cannot download MNIST from its public address (the host sends no
// cross-origin header), so the four files are fetched at build time and served with the app from
// `mnist/`. About 11 MB; they are not in the repository.
val fetchMnist by tasks.registering {
    val files = listOf(
        "train-images-idx3-ubyte.gz",
        "train-labels-idx1-ubyte.gz",
        "t10k-images-idx3-ubyte.gz",
        "t10k-labels-idx1-ubyte.gz",
    )
    val source = "https://storage.googleapis.com/cvdf-datasets/mnist"
    val target = layout.buildDirectory.dir("generated/mnist")
    inputs.property("files", files)
    inputs.property("source", source)
    outputs.dir(target)
    doLast {
        val folder = target.get().dir("mnist").asFile.apply { mkdirs() }
        for (name in files) {
            val file = folder.resolve(name)
            if (file.exists() && file.length() > 0) continue
            val part = folder.resolve("$name.part")
            URI("$source/$name").toURL().openStream().use { input ->
                part.outputStream().use { input.copyTo(it) }
            }
            check(part.renameTo(file)) { "Could not move $part to $file" }
        }
    }
}

kotlin.sourceSets.named("wasmJsMain") {
    resources.srcDir(fetchMnist)
}
