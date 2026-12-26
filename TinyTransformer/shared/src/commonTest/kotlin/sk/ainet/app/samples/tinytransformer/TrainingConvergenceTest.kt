package sk.ainet.app.samples.tinytransformer

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Trains the model the way the demo does with its default settings and checks
 * what a visitor sees afterwards: the loss curve falls and the German prompts
 * get the continuations from the corpus.
 *
 * The test is in the shared test set on purpose. It runs on the JVM, on the iOS
 * simulator and, as JavaScript and as Wasm, in a headless browser, so
 * "trains in your browser" is checked and not only compiled. The run is seeded
 * and has no shuffle, so every target trains the same model.
 */
class TrainingConvergenceTest {

    @Test
    fun defaultTrainingLearnsTheGermanCorpus() = runTest {
        val vocab = WordTokenizer.buildVocab(DEFAULT_CORPUS, DEFAULT_MAX_VOCAB)
        val windows = WordTokenizer.windows(DEFAULT_CORPUS, vocab, DEFAULT_CONTEXT_LEN)
        val trainer = TinyTransformerTrainer(vocab, windows, DEFAULT_CONTEXT_LEN)

        val losses = mutableListOf<Float>()
        trainer.train(epochs = DEFAULT_EPOCHS, learningRate = DEFAULT_LEARNING_RATE).collect { progress ->
            losses += progress.loss
        }

        assertEquals(DEFAULT_EPOCHS, losses.size, "one loss value per epoch")
        val first = losses.first()
        val last = losses.last()
        assertTrue(losses.all { it.isFinite() }, "every loss must be finite")
        assertTrue(last < first * 0.5f, "loss should at least halve: first=$first last=$last")
        assertTrue(last < 1.0f, "final loss should be below 1.0, was $last")

        val predictor = trainer.predictor()
        fun top(prompt: String, k: Int): List<String> =
            assertNotNull(predictor.predictNext(prompt)).topK.take(k).map { it.first }

        // After the article, the three animals of the corpus.
        assertEquals(setOf("hund", "fisch", "hamster"), top("Der", 3).toSet(), "after 'der'")

        // After an animal, both of its verbs are among the first three words.
        val verbs = mapOf(
            "Der Hund" to setOf("bellt", "frisst"),
            "Der Fisch" to setOf("schwimmt", "knabbert"),
            "Der Hamster" to setOf("rennt", "mag"),
        )
        for ((prompt, expected) in verbs) {
            val top3 = top(prompt, 3)
            assertTrue(top3.containsAll(expected), "'$prompt' should continue with $expected, got $top3")
        }

        // After the verb, the last word of the sentence is the first choice.
        // "körner" also checks that an umlaut survives tokenizer and vocabulary.
        val endings = mapOf(
            "Der Hund bellt" to "laut",
            "Der Hund frisst" to "knochen",
            "Der Fisch schwimmt" to "ruhig",
            "Der Fisch knabbert" to "futter",
            "Der Hamster rennt" to "schnell",
            "Der Hamster mag" to "körner",
        )
        for ((prompt, expected) in endings) {
            assertEquals(expected, top(prompt, 1).single(), "'$prompt'")
        }
    }
}
