package sk.ainet.clean.domain.training

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import sk.ainet.data.mnist.MNIST
import sk.ainet.data.mnist.MNISTConstants
import sk.ainet.data.mnist.MNISTDataset
import sk.ainet.data.mnist.MNISTLoaderConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private fun origin(): String = js("window.location.origin")

/**
 * What a visitor of the web demo does, in a real browser: load MNIST from the address the page is
 * served from, train with the Training tab's default settings (the first 10 000 images, 3 epochs)
 * as Wasm, and read the 10 000 test images.
 *
 * The test server serves the files of the web build at `/mnist/` (karma.config.d/mnist-files.js),
 * the place the web app loads them from.
 */
class MnistInBrowserTest {

    @Test
    fun the_default_run_in_the_browser_reads_more_than_92_of_100_test_images() = runTest(timeout = 5.minutes) {
        val base = origin()
        val config = MNISTLoaderConfig(
            trainImagesUri = "$base/mnist/${MNISTConstants.TRAIN_IMAGES_FILENAME}",
            trainLabelsUri = "$base/mnist/${MNISTConstants.TRAIN_LABELS_FILENAME}",
            testImagesUri = "$base/mnist/${MNISTConstants.TEST_IMAGES_FILENAME}",
            testLabelsUri = "$base/mnist/${MNISTConstants.TEST_LABELS_FILENAME}",
        )
        val train = MNIST.loadTrain(config)
        val test = MNIST.loadTest(config)
        assertEquals(60_000, train.images.size)
        assertEquals(10_000, test.images.size)

        val trainer = MnistTrainer(seed = 42)
        val reports = trainer.train(MNISTDataset(train.images.subList(0, 10_000)), test).toList()

        // The JVM measures 0.9044, 0.9254, 0.9365 with this seed (MnistAccuracyJvmTest).
        val accuracies = reports.map { it.validation!!.metrics.getValue(MnistTrainer.ACCURACY) }
        assertEquals(3, accuracies.size)
        assertTrue(accuracies.last() > 0.92, "test accuracy per epoch: $accuracies")
        println("MNIST in the browser, test accuracy per epoch: $accuracies")
    }
}
