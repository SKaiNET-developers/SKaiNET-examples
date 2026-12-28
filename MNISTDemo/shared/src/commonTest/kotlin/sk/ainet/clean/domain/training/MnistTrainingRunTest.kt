package sk.ainet.clean.domain.training

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The run of the Training tab, with its data and its default settings: 500 digit-like patterns
 * to train on, 100 held back, 10 epochs, batches of 32, learning rate 0.01.
 *
 * A shared test, so it runs on the JVM and, as Wasm, in a headless browser: training in the
 * browser is checked and not only compiled. The data and the initial weights are seeded and
 * the run has no shuffle.
 */
class MnistTrainingRunTest {

    @Test
    fun the_default_run_learns_the_patterns_and_reports_what_the_screen_shows() = runTest {
        val (images, labels) = SyntheticDigits.generate(600)
        val trainer = MnistTrainer(seed = 42)

        val reports = trainer.train(
            images = images.take(500),
            labels = labels.take(500),
            validationImages = images.drop(500),
            validationLabels = labels.drop(500),
        ).toList()

        // Every epoch is reported, complete, with a validation loss and accuracy.
        assertEquals((1..10).toList(), reports.map { it.epoch })
        assertTrue(reports.all { it.complete && it.steps == 16 }, "16 batches of 32 in 500 images")
        assertNull(reports.last().stoppedBy, "the run should not end early")
        val validationLosses = reports.map { assertNotNull(it.validation?.loss) }
        val accuracies = reports.map { assertNotNull(it.validation?.metrics?.get(MnistTrainer.ACCURACY)) }

        // It learns: both losses fall, and the accuracy on patterns it has not seen goes from
        // 0.13 after the first epoch to 0.64 after the tenth, and is still rising there.
        assertTrue(reports.last().loss < reports.first().loss * 0.8, "training loss: ${reports.map { it.loss }}")
        assertTrue(validationLosses.last() < validationLosses.first() * 0.8, "validation loss: $validationLosses")
        assertTrue(accuracies.first() < 0.3 && accuracies.last() >= 0.6, "validation accuracy: $accuracies")

        // The weights kept are those of the epoch with the lowest validation loss.
        assertEquals(validationLosses.indexOf(validationLosses.min()) + 1, trainer.bestEpoch)

        // The look inside the model: both layers, with finite numbers and histograms.
        val watched = assertNotNull(trainer.watched.value)
        assertEquals(
            setOf("fc1.weight", "fc1.bias", "fc2.weight", "fc2.bias"),
            watched.parameters.map { it.name.substringAfterLast('/') }.toSet(),
        )
        for (parameter in watched.parameters) {
            assertTrue(parameter.isFinite, "${parameter.name} is finite")
            assertNotNull(parameter.gradients, "${parameter.name} gradients")
            assertNotNull(parameter.updateRatio, "${parameter.name} update ratio")
            assertEquals(MnistTrainer.HISTOGRAM_BUCKETS, assertNotNull(parameter.weightHistogram).buckets)
            assertEquals(MnistTrainer.HISTOGRAM_BUCKETS, assertNotNull(parameter.gradientHistogram).buckets)
        }
    }

    @Test
    fun a_run_without_validation_data_has_no_best_epoch_and_runs_to_the_end() = runTest {
        val (images, labels) = SyntheticDigits.generate(64)
        val trainer = MnistTrainer()

        val reports = trainer.train(images, labels, epochs = 2).toList()

        assertEquals(listOf(1, 2), reports.map { it.epoch })
        assertTrue(reports.all { it.validation == null })
        assertNull(trainer.bestEpoch)
    }
}
