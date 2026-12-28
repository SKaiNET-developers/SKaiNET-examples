package sk.ainet.app.samples.sinus

import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SinusTrainerTest {

    @Test
    fun testTrainingStarts() = runTest {
        val trainer = SinusTrainer()
        val progress = trainer.train(epochs = 1).last()
        assertTrue(progress.epoch == 1)
        assertTrue(progress.loss >= 0.0)
    }

    @Test
    fun reportsTheFirstEveryFifthAndTheLastEpoch() = runTest {
        val reports = SinusTrainer().train(epochs = 12, patience = 12).toList()
        assertEquals(listOf(1, 5, 10, 12), reports.map { it.epoch })
        assertNull(reports.last().stoppedBy)
    }

    /**
     * The run of the Training screen with its default settings and a seed. A shared test, so it runs
     * on the JVM, on the iOS simulator and, as JavaScript and as Wasm, in a headless browser.
     */
    @Test
    fun theDefaultRunLearnsTheSineAndKeepsItsBestEpoch() = runTest {
        val trainer = SinusTrainer(seed = 42)
        val reports = trainer.train().toList()

        // Measured on the JVM: the error on the validation points falls from 0.5 to 0.0002, the
        // run ends after epoch 960 and keeps the weights of epoch 910. The targets round a little
        // differently, so on some the run goes on to epoch 1000; the error is checked on all.
        val error = assertNotNull(reports.last().validation?.loss)
        assertTrue(error < 0.001, "validation error $error")
        val best = assertNotNull(trainer.bestEpoch)
        assertTrue(best <= reports.last().epoch, "best epoch $best of ${reports.last().epoch}")
    }

    @Test
    fun endsEarlyWhenTheLossDoesNotImprove() = runTest {
        // Without a learning rate the loss never changes: epoch 1 is the best, 2 to 4 don't improve.
        val reports = SinusTrainer().train(epochs = 100, lr = 0.0, patience = 3).toList()
        assertEquals(4, reports.last().epoch)
        assertNotNull(reports.last().stoppedBy)
    }
}
