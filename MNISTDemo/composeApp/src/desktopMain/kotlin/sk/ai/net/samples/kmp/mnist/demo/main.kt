package sk.ai.net.samples.kmp.mnist.demo

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() {
    configureMnistDemo()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "MNIST Demo",
        ) {
            App()
        }
    }
}
