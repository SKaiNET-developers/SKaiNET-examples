package sk.ai.net.samples.kmp.mnist.demo

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.browser.window
import sk.ai.net.samples.kmp.mnist.demo.training.MnistData
import sk.ainet.data.mnist.MNISTConstants
import sk.ainet.data.mnist.MNISTLoaderConfig

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // The page loads MNIST from the folder it is served from: see MnistData.
    val base = window.location.href.substringBefore('#').substringBefore('?').substringBeforeLast('/')
    MnistData.config = MNISTLoaderConfig(
        trainImagesUri = "$base/mnist/${MNISTConstants.TRAIN_IMAGES_FILENAME}",
        trainLabelsUri = "$base/mnist/${MNISTConstants.TRAIN_LABELS_FILENAME}",
        testImagesUri = "$base/mnist/${MNISTConstants.TEST_IMAGES_FILENAME}",
        testLabelsUri = "$base/mnist/${MNISTConstants.TEST_LABELS_FILENAME}",
    )

    configureMnistDemo()
    ComposeViewport(document.body!!) {
        App()
    }
}
