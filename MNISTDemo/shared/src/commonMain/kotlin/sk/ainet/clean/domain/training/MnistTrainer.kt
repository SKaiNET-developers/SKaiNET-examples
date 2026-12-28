package sk.ainet.clean.domain.training

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import sk.ainet.context.CpuExecutionContext
import sk.ainet.data.mnist.MNISTDataset
import sk.ainet.lang.graph.forTraining
import sk.ainet.lang.graph.recording
import sk.ainet.lang.model.exportWeightsToBytes
import sk.ainet.lang.model.mnistMlp
import sk.ainet.lang.nn.Module
import sk.ainet.lang.nn.dsl.training
import sk.ainet.lang.nn.loss.CrossEntropyLoss
import sk.ainet.lang.nn.metrics.Accuracy
import sk.ainet.lang.nn.optim.adam
import sk.ainet.lang.nn.training.Batch
import sk.ainet.lang.nn.training.BestCheckpoint
import sk.ainet.lang.nn.training.CheckpointContent
import sk.ainet.lang.nn.training.EpochReport
import sk.ainet.lang.nn.training.Watch
import sk.ainet.lang.nn.training.WatchedParameter
import sk.ainet.lang.nn.training.epochs
import sk.ainet.lang.nn.training.evaluateYielding
import sk.ainet.lang.nn.training.stepFlow
import sk.ainet.lang.nn.training.stopWhen
import sk.ainet.lang.nn.training.untilNoImprovement
import sk.ainet.lang.tensor.Shape
import sk.ainet.lang.types.FP32
import sk.ainet.lang.types.Int32

/**
 * MNIST digit classifier trainer using SKaiNET training capabilities.
 *
 * Trains the sample's MLP ([mnistMlp]: 784 -> 500 -> 10, ReLU in between), the same network the
 * pretrained `mnist_mlp.gguf` fits, so [exportWeights] produces bytes the inference model loads
 * unchanged.
 *
 * @param seed the seed of the initial weights; the same seed gives the same model and, as the run has
 *   no shuffle, the same training. `null` for different weights every time.
 */
class MnistTrainer(seed: Long? = null) {
    private val baseCtx = CpuExecutionContext()
    private val trainCtx = baseCtx.forTraining(seed)

    private val evalCtx = baseCtx.recording()

    private val model: Module<FP32, Float> = mnistMlp(trainCtx)

    fun getModel(): Module<FP32, Float> = model

    /**
     * The current weights as an FP32 GGUF in the layout of the shipped `mnist_mlp.gguf`
     * (`fc1.weight`, `fc1.bias`, `fc2.weight`, `fc2.bias`, `general.architecture = mnist-fc`),
     * ready for the weights repository and [sk.ainet.lang.model.loadWeightsFromBytes].
     */
    fun exportWeights(): ByteArray = exportWeightsToBytes(model, ARCHITECTURE)

    /** The epoch whose weights the last finished run kept, or `null` before the first one. */
    var bestEpoch: Int? = null
        private set

    private val _watched = MutableStateFlow<WatchedStep?>(null)

    /** The newest look inside the model during a run: gradients, weights and update ratio of every layer. */
    val watched: StateFlow<WatchedStep?> = _watched.asStateFlow()

    /**
     * Trains the model and reports every epoch. Each line of the run is one piece of SKaiNET's
     * training API:
     *
     * - `stepFlow` runs the steps as a flow. It gives way after every step, so the page stays
     *   responsive where training shares its thread (JS/Wasm), and cancelling the collector ends
     *   the run after the running step.
     * - `Watch` adds to some steps what the model looks like inside; [watched] has the newest.
     * - `stopWhen` ends the run at the step where a weight or a gradient is no longer a finite number.
     * - `epochs` turns steps into [EpochReport]s and `evaluateYielding` adds the loss and the
     *   accuracy on the validation data ([EpochReport.validation], the accuracy under [ACCURACY]).
     * - `BestCheckpoint` keeps the weights of the epoch with the lowest validation loss.
     * - `untilNoImprovement` ends the run when that loss has not improved for [patience] epochs.
     *
     * When the run ends, the best weights are put back, so the model that is exported is the best
     * one and not the last one; [bestEpoch] says which epoch that was. The last report says in
     * [EpochReport.stoppedBy] why the run ended early, if it did. A run that is cancelled keeps
     * the weights it has. Without validation data there is no best epoch and no early stopping.
     *
     * The recipe is the usual one for this network: cross-entropy on the ten scores, Adam, batches
     * of 64. Measured on the JVM with seed 42: trained on the 60 000 images of MNIST it reads 95.2 of
     * 100 test images correctly after one epoch and 97.0 after three; on the first 10 000 images,
     * 93.7 after three.
     *
     * @param train the images to train on
     * @param validation images the model is not trained on, or `null` for no validation
     * @param patience epochs without a better validation loss before the run ends
     * @param watchEvery a step in this many is watched
     */
    fun train(
        train: MNISTDataset,
        validation: MNISTDataset? = null,
        epochs: Int = 3,
        batchSize: Int = 64,
        lr: Double = 0.001,
        patience: Int = 3,
        watchEvery: Int = 20,
    ): Flow<EpochReport> = flow {
        require(train.images.isNotEmpty()) { "Training data cannot be empty" }

        val runner = training<FP32, Float> {
            model { model }
            loss { CrossEntropyLoss() }
            optimizer {
                adam(lr = lr).apply {
                    model.trainableParameters().forEach { addParameter(it) }
                }
            }
        }

        val batches = train.toBatches(batchSize)
        val validationBatches = validation?.takeIf { it.images.isNotEmpty() }?.toBatches(VALIDATION_BATCH_SIZE)
        val metrics = listOf(Accuracy())
        val watch = Watch.all(model, every = watchEvery, histogramBuckets = HISTOGRAM_BUCKETS)
        val best = BestCheckpoint(runner, CheckpointContent.WEIGHTS) { it.validation?.loss ?: Double.NaN }
        bestEpoch = null

        val run = runner.stepFlow(trainCtx, batches, watch = watch)
            .onEach { step -> if (step.watched.isNotEmpty()) _watched.value = WatchedStep(step.epoch, step.step, step.watched) }
            .stopWhen("a weight or a gradient is not a finite number") { step -> step.watched.any { !it.isFinite } }
            .epochs(validationBatches?.let { data -> { runner.evaluateYielding(trainCtx, data, metrics) } })
            .onEach(best::offer)

        emitAll(
            (if (validationBatches == null) run else run.untilNoImprovement(patience) { it.validation?.loss ?: Double.NaN })
                .take(epochs)
        )

        bestEpoch = best.checkpoint?.let { best.restore().epoch }
    }

    /**
     * Classify a single digit image using the trained model.
     *
     * @param image Flattened 28x28 image (784 floats, normalized 0-1)
     * @return Predicted digit (0-9)
     */
    fun predict(image: FloatArray): Int {
        require(image.size == 784) { "Image must be 784 floats (28x28)" }

        val input = baseCtx.fromFloatArray<FP32, Float>(
            Shape(1, 784),
            FP32::class,
            image
        )
        val output = model.forward(input, evalCtx)
        return argmax(output, 0, 10)
    }

    /**
     * Images as batches: pixels as numbers from 0 to 1 in `(N, 784)`, labels as class numbers in `(N)`.
     *
     * A batch is made when the run asks for it and not before, so the data stays in memory as the
     * bytes it came in (47 MB for the 60 000 training images) and not as four times that in floats.
     */
    private fun MNISTDataset.toBatches(batchSize: Int): Iterable<Batch<FP32, Float>> = Iterable {
        images.asSequence().chunked(batchSize).map { chunk ->
            val pixels = FloatArray(chunk.size * 784)
            chunk.forEachIndexed { row, sample ->
                for (p in 0 until 784) pixels[row * 784 + p] = (sample.image[p].toInt() and 0xFF) / 255f
            }
            val labels = IntArray(chunk.size) { chunk[it].label.toInt() }
            baseCtx.fromFloatArray<FP32, Float>(Shape(chunk.size, 784), FP32::class, pixels) to
                baseCtx.fromIntArray<Int32, Int>(Shape(chunk.size), Int32::class, labels)
        }.iterator()
    }

    companion object {
        /** The key of the accuracy in [sk.ainet.lang.nn.training.Evaluation.metrics]. */
        const val ACCURACY = "accuracy"

        /** The buckets of the weight and gradient histograms in [watched]. */
        const val HISTOGRAM_BUCKETS = 24

        /** Validation needs no gradients, so its batches can be large. */
        const val VALIDATION_BATCH_SIZE = 500

        /** The `general.architecture` value of the shipped MLP file. */
        const val ARCHITECTURE = "mnist-fc"
    }

    private fun argmax(tensor: sk.ainet.lang.tensor.Tensor<FP32, Float>, sampleIndex: Int, numClasses: Int): Int {
        var maxIndex = 0
        var maxValue = Float.NEGATIVE_INFINITY

        for (j in 0 until numClasses) {
            val value = tensor.data[sampleIndex, j]
            if (value > maxValue) {
                maxValue = value
                maxIndex = j
            }
        }
        return maxIndex
    }
}

/** What a [Watch] saw of the model in one training step. */
class WatchedStep(
    val epoch: Int,
    /** The step within its epoch, counted from 1. */
    val step: Int,
    /** One entry for each parameter of each layer, such as `fc1.weight`. */
    val parameters: List<WatchedParameter>,
)
