package sk.ainet.app.samples.sinus

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.yield
import sk.ainet.context.DirectCpuExecutionContext
import sk.ainet.context.Phase
import sk.ainet.lang.graph.DefaultGradientTape
import sk.ainet.lang.graph.DefaultGraphExecutionContext
import sk.ainet.lang.nn.dsl.sequential
import sk.ainet.lang.nn.dsl.training
import sk.ainet.lang.nn.loss.MSELoss
import sk.ainet.lang.nn.optim.adamw
import sk.ainet.lang.nn.training.EpochReport
import sk.ainet.lang.nn.training.epochs
import sk.ainet.lang.nn.training.untilNoImprovement
import sk.ainet.lang.tensor.relu
import sk.ainet.lang.types.FP32
import kotlin.math.PI
import kotlin.math.sin

class SinusTrainer {
    private val baseCtx = DirectCpuExecutionContext()
    private val trainCtx = DefaultGraphExecutionContext(
        baseOps = baseCtx.ops,
        phase = Phase.TRAIN,
        createTapeFactory = { _ -> DefaultGradientTape() }
    )

    private val model = sequential<FP32, Float>(trainCtx) {
        input(1)
        dense(16, "linear-1") { weights { randn(std = 0.1f) } }
        activation { it.relu() }
        dense(16, "linear-2") { weights { randn(std = 0.1f) } }
        activation { it.relu() }
        dense(1, "linear-3") { weights { randn(std = 0.1f) } }
    }
    
    fun getModel() = model

    /**
     * Trains the model and reports every fifth epoch, the first and the last one.
     *
     * The run ends after [epochs] epochs, or earlier when the loss has not improved for [patience]
     * epochs in a row. Then the last report says so in `stoppedBy`.
     */
    fun train(
        epochs: Int = 1000,
        batchSize: Int = 64,
        lr: Double = 0.001,
        patience: Int = 50,
    ): Flow<EpochReport> = flow {
        val xValues = FloatArray(batchSize) { i ->
            (i.toFloat() / (batchSize - 1)) * (PI.toFloat() / 2f)
        }
        val yValues = FloatArray(batchSize) { i -> sin(xValues[i].toDouble()).toFloat() }

        val inputs = baseCtx.fromFloatArray<FP32, Float>(sk.ainet.lang.tensor.Shape(batchSize, 1), FP32::class, xValues)
        val targets = baseCtx.fromFloatArray<FP32, Float>(sk.ainet.lang.tensor.Shape(batchSize, 1), FP32::class, yValues)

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

        runner.epochs(trainCtx, listOf(inputs to targets))
            .untilNoImprovement(patience) { it.loss }
            .take(epochs)
            .filter { it.epoch % 5 == 0 || it.epoch == 1 || it.epoch == epochs || it.stoppedBy != null }
            .forEach { report ->
                emit(report)
                yield() // lets the UI draw where training shares its thread (JS/Wasm)
            }
    }
}
