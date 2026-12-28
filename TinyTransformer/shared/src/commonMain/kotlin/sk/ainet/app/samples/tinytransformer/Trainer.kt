package sk.ainet.app.samples.tinytransformer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import sk.ainet.context.CpuExecutionContext
import sk.ainet.lang.graph.DefaultGradientTape
import sk.ainet.lang.graph.forTraining
import sk.ainet.lang.graph.recording
import sk.ainet.lang.nn.dsl.training
import sk.ainet.lang.nn.loss.CrossEntropyLoss
import sk.ainet.lang.nn.optim.sgd
import sk.ainet.lang.nn.training.epochs
import sk.ainet.lang.nn.training.stepFlow
import sk.ainet.lang.nn.training.stopWhen
import sk.ainet.lang.tensor.Shape
import sk.ainet.lang.tensor.Tensor
import sk.ainet.lang.types.FP32

/**
 * Trains the [TinyTransformer] on the tokenized corpus with the SKaiNET
 * training DSL: `training { model / loss / optimizer }` and the run as a flow
 * (`stepFlow`, `stopWhen`, `epochs`) on a training context.
 *
 * Mirrors the original KI-ENNA page: cross-entropy on next-token prediction
 * (pad positions masked via zeroed one-hot rows), plain SGD, one window per
 * optimizer step.
 */
class TinyTransformerTrainer(
    val vocab: Vocab,
    val windows: List<TrainingWindow>,
    val contextLen: Int,
    dModel: Int = EMBEDDING_DIM,
    seed: Int = 42,
) {
    private val baseCtx = CpuExecutionContext()
    private val trainCtx = baseCtx.forTraining()
    private val evalCtx = baseCtx.recording { createTapeFactory = { _ -> DefaultGradientTape() } }

    // Parameters must live on the training context so the tape sees them.
    val model = TinyTransformer(vocab.size, contextLen, dModel, trainCtx, seed)

    private class Encoded(
        val x: Tensor<FP32, Float>,
        val y: Tensor<FP32, Float>,
        val tokens: List<String>,
        val realTokenCount: Int,
    )

    private val dataset: List<Encoded> = windows.map { window ->
        Encoded(
            x = encodeInput(window.inputIds),
            y = oneHotTargets(window.targetIds),
            tokens = window.inputIds.map(vocab::tokenOf),
            realTokenCount = window.targetIds.count { it != Vocab.PAD },
        )
    }

    fun predictor(): Predictor = Predictor(model, vocab, contextLen, evalCtx)

    /** Token → current embedding vector (first [dims] components), specials excluded. */
    fun embeddingTable(dims: Int = 6): List<Pair<String, FloatArray>> =
        (Vocab.SPECIALS.size until vocab.size).map { id ->
            vocab.tokenOf(id) to model.embeddingRow(id, dims)
        }

    /**
     * Cold flow emitting once per epoch. The run is SKaiNET's training run as a flow:
     *
     * - `stepFlow` runs the steps and gives way after every one, which keeps the UI alive on
     *   single-threaded targets (JS/Wasm in the browser); cancelling the collector ends the run
     *   after the running step, which is how Stop works.
     * - `stopWhen` ends the run when the loss is no longer a finite number, as happens with a
     *   learning rate that is too high.
     * - `epochs` turns the steps into one report for each epoch, with the mean of their losses.
     *
     * The last progress has `isCompleted` set, whether the run reached [epochs] or ended early.
     */
    fun train(epochs: Int, learningRate: Float): Flow<TrainingProgress> = flow {
        val runner = training<FP32, Float> {
            model { model }
            loss { CrossEntropyLoss() }
            optimizer {
                sgd(lr = learningRate.toDouble()).apply {
                    model.trainableParameters().forEach { addParameter(it) }
                }
            }
        }

        val batches = dataset.map { it.x to it.y }

        emitAll(
            runner.stepFlow(trainCtx, batches)
                .stopWhen("the loss is not a finite number") { !it.loss.isFinite() }
                // The MEAN reduction averages over all T positions including the zeroed pad
                // rows; rescale so the reported loss is per real token, like the reference
                // implementation.
                .map { step -> step.copy(loss = step.loss * contextLen / maxOf(1, dataset[step.step - 1].realTokenCount)) }
                .epochs()
                .take(epochs)
                .map { report ->
                    // Stable heatmap: always snapshot the first window (eval phase, no tape).
                    val probe = dataset.first()
                    model.forward(probe.x, evalCtx)
                    TrainingProgress(
                        epoch = report.epoch,
                        loss = report.loss.toFloat(),
                        attention = AttentionSnapshot(probe.tokens, model.lastAttention.copyOf(), contextLen),
                        isCompleted = report.epoch == epochs || report.stoppedBy != null,
                    )
                }
        )
    }

    private fun encodeInput(inputIds: List<Int>): Tensor<FP32, Float> =
        trainCtx.fromFloatArray(
            Shape(contextLen), FP32::class,
            FloatArray(contextLen) { i -> inputIds[i].toFloat() }
        )

    /**
     * One-hot FP32 targets `[T, V]`. Pad positions get an all-zero row: with
     * soft targets the cross-entropy of a zero row is exactly 0, which is the
     * pad masking. (Int32 index targets would bypass the gradient tape.)
     *
     * Created on the training context: the loss multiplies `targets * logProbs`
     * with the targets tensor as receiver, so the targets' ops must be the
     * taped graph ops or the loss would detach from the gradient tape.
     */
    private fun oneHotTargets(targetIds: List<Int>): Tensor<FP32, Float> {
        val vocabSize = vocab.size
        val values = FloatArray(contextLen * vocabSize)
        for (t in 0 until contextLen) {
            val target = targetIds[t]
            if (target != Vocab.PAD) {
                values[t * vocabSize + target] = 1f
            }
        }
        return trainCtx.fromFloatArray(Shape(contextLen, vocabSize), FP32::class, values)
    }
}
