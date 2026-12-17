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

    @Test
    fun endsEarlyWhenTheLossDoesNotImprove() = runTest {
        // Without a learning rate the loss never changes: epoch 1 is the best, 2 to 4 don't improve.
        val reports = SinusTrainer().train(epochs = 100, lr = 0.0, patience = 3).toList()
        assertEquals(4, reports.last().epoch)
        assertNotNull(reports.last().stoppedBy)
    }
}
