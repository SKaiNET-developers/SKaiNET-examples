import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

kotlin {
    jvmToolchain(21)

    android {
        namespace = "sk.ainet.apps.kllama.chat.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }

    iosArm64()
    iosSimulatorArm64()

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
            implementation(libs.kotlinx.coroutines)
            implementation(libs.kotlinx.io.core)
            implementation(libs.kotlinx.datetime)

            // SKaiNET core
            implementation(libs.skainet.lang.core)
            implementation(libs.skainet.lang.models)

            // SKaiNET compilation
            implementation(libs.skainet.compile.core)

            // SKaiNET backend
            implementation(libs.skainet.backend.cpu)

            // SKaiNET I/O
            implementation(libs.skainet.io.core)
            implementation(libs.skainet.io.gguf)

            // SKaiNET-transformers: Llama + Qwen inference. Promoted to api()
            // so the composeApp playground UI can call Tokenizer / OptimizedLLMRuntime
            // / QwenNetworkLoader directly.
            api(libs.skainet.inference.llama)
            api(libs.skainet.inference.qwen)
            api(libs.skainet.llm)
            api(libs.skainet.lang.core)
            api(libs.skainet.backend.cpu)
            api(libs.skainet.io.gguf)
            api(libs.skainet.io.core)
        }
        jvmMain.dependencies {
            // SKaiNET-transformers agent module (ChatMLTemplate, ChatMessage) for the chat prompt;
            // the runtime and tokenizer come from the common llm/llama modules above.
            implementation(libs.skainet.kllama.agents)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmTest.dependencies {
            // The same native kernels :composeApp ships on desktop, so the spike runs the
            // packed matmuls the way the app does instead of on the scalar reference kernels.
            implementation(libs.skainet.backend.native.cpu)
        }
        wasmJsMain.dependencies {
            implementation(libs.kotlinx.browser)
        }
    }
}

tasks.withType<Test>().configureEach {
    // SIMD-accelerated CPU ops via JDK Vector API (incubator). The same
    // flag set as :composeApp:run uses, so jvmTest exercise the SIMD path
    // we ship in production.
    jvmArgs(
        "--add-modules", "jdk.incubator.vector",
        "--enable-preview",
        "--enable-native-access=ALL-UNNAMED",
        "-Dskainet.cpu.vector.enabled=true",
    )
}
