package sk.ainet.clean.domain.training

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import sk.ainet.data.mnist.MNIST
import sk.ainet.data.mnist.MNISTDataset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The number the Training tab is about: the trainer on MNIST itself, with the tab's default
 * settings (the first 10 000 training images, 3 epochs, batches of 64, Adam with 0.001), read
 * against the 10 000 test images.
 *
 * It downloads MNIST (about 11 MB, cached after the first run), so it is a JVM test.
 * [MnistTrainingRunTest] checks the same run without a download on every target.
 */
class MnistAccuracyJvmTest {

    @Test
    fun the_default_run_reads_more_than_92_of_100_test_images() = runBlocking {
        val train = MNIST.loadTrain()
        val test = MNIST.loadTest()
        assertEquals(60_000, train.images.size)
        assertEquals(10_000, test.images.size)

        val trainer = MnistTrainer(seed = 42)
        val reports = trainer.train(MNISTDataset(train.images.subList(0, 10_000)), test).toList()

        // Measured with seed 42: 0.9044, 0.9254, 0.9365.
        val accuracies = reports.map { it.validation!!.metrics.getValue(MnistTrainer.ACCURACY) }
        assertEquals(3, accuracies.size)
        assertTrue(accuracies.last() > 0.92, "test accuracy per epoch: $accuracies")
    }
}
