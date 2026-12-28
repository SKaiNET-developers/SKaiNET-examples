package sk.ainet.app.samples.sinus

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import sk.ainet.context.CpuExecutionContext
import sk.ainet.lang.graph.forTraining
import sk.ainet.lang.nn.dsl.sequential
import sk.ainet.lang.nn.dsl.training
import sk.ainet.lang.nn.loss.MSELoss
import sk.ainet.lang.nn.optim.adamw
import sk.ainet.lang.nn.training.Batch
import sk.ainet.lang.nn.training.BestCheckpoint
import sk.ainet.lang.nn.training.CheckpointContent
import sk.ainet.lang.nn.training.EpochReport
import sk.ainet.lang.nn.training.epochFlow
import sk.ainet.lang.nn.training.stopWhen
import sk.ainet.lang.nn.training.untilNoImprovement
import sk.ainet.lang.tensor.Shape
import sk.ainet.lang.tensor.relu
import sk.ainet.lang.types.FP32
import kotlin.math.PI
import kotlin.math.sin

/**
 * Trains a small network (1 -> 16 -> 16 -> 1) to approximate `sin(x)` between 0 and pi/2.
 *
 * @param seed the seed of the initial weights; the same seed gives the same model and the same
 *   training. `null` for different weights every time.
 */
class SinusTrainer(seed: Long? = null) {
    private val baseCtx = CpuExecutionContext()
    private val trainCtx = baseCtx.forTraining(seed)

    // The random source of the context, so that a seeded context gives the same weights every
    // time. An explicit initializer uses Random.Default when it is given none.
    private val model = sequential<FP32, Float>(trainCtx) {
        input(1)
        dense(16, "linear-1") { weights { randn(std = 0.1f, random = trainCtx.random) } }
        activation { it.relu() }
        dense(16, "linear-2") { weights { randn(std = 0.1f, random = trainCtx.random) } }
        activation { it.relu() }
        dense(1, "linear-3") { weights { randn(std = 0.1f, random = trainCtx.random) } }
    }

    fun getModel() = model

    /** The epoch whose weights the last finished run kept, or `null` before the first one. */
    var bestEpoch: Int? = null
        private set

    /**
     * Trains the model and reports every fifth epoch, the first and the last one.
     *
     * The run is SKaiNET's training run as a flow:
     *
     * - `epochFlow` trains on [batchSize] points and, after every epoch, measures the error on
     *   points between them that the model is not trained on ([EpochReport.validation]). It gives
     *   way after every step, so the page stays responsive where training shares its thread
     *   (JS/Wasm), and cancelling the collector ends the run.
     * - `BestCheckpoint` keeps the weights of the epoch with the lowest validation error.
     * - `stopWhen` ends the run when the loss is no longer a finite number.
     * - `untilNoImprovement` ends it when the validation error has not improved for [patience]
     *   epochs in a row.
     *
     * With the default settings and seed 42 the run ends on the JVM after 960 epochs with an error
     * of 0.0002 on the validation points, and keeps the weights of epoch 910. Other targets round
     * a little differently and may run to the last epoch.
     *
     * The run ends after [epochs] epochs at the latest. When it ends earlier, the last report says
     * why in `stoppedBy`. Then the best weights are put back; [bestEpoch] says which epoch that was.
     */
    fun train(
        epochs: Int = 1000,
        batchSize: Int = 64,
        lr: Double = 0.01,
        patience: Int = 50,
    ): Flow<EpochReport> = flow {
        // Training points from 0 to pi/2, and validation points halfway between them.
        val step = (PI.toFloat() / 2f) / (batchSize - 1)
        val train = pointsOf(FloatArray(batchSize) { i -> i * step })
        val validation = pointsOf(FloatArray(batchSize - 1) { i -> (i + 0.5f) * step })

        val runner = training<FP32, Float> {
            model { model }
            loss { MSELoss() }
            optimizer {
                adamw(lr = lr, weightDecay = 0.01).apply {
                    model.trainableParameters().forEach {
                        addParameter(it)
                    }
                }
            }
        }

        val best = BestCheckpoint(runner, CheckpointContent.WEIGHTS) { it.validation!!.loss!! }
        bestEpoch = null

        emitAll(
            runner.epochFlow(trainCtx, listOf(train), listOf(validation))
                .onEach(best::offer)
                .stopWhen("the loss is not a finite number") { !it.loss.isFinite() }
                .untilNoImprovement(patience) { it.validation!!.loss!! }
                .take(epochs)
                .filter { it.epoch % 5 == 0 || it.epoch == 1 || it.epoch == epochs || it.stoppedBy != null }
        )

        bestEpoch = best.checkpoint?.let { best.restore().epoch }
    }

    /** One batch: the points [x] as inputs and `sin(x)` as targets, both of shape `(N, 1)`. */
    private fun pointsOf(x: FloatArray): Batch<FP32, Float> {
        val y = FloatArray(x.size) { i -> sin(x[i].toDouble()).toFloat() }
        return baseCtx.fromFloatArray<FP32, Float>(Shape(x.size, 1), FP32::class, x) to
            baseCtx.fromFloatArray<FP32, Float>(Shape(x.size, 1), FP32::class, y)
    }
}
