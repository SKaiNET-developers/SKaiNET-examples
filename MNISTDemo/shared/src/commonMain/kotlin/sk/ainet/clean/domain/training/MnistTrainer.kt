package sk.ainet.clean.domain.training

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.yield
import sk.ainet.context.DirectCpuExecutionContext
import sk.ainet.context.Phase
import sk.ainet.lang.graph.DefaultGradientTape
import sk.ainet.lang.graph.DefaultGraphExecutionContext
import sk.ainet.lang.model.exportWeightsToBytes
import sk.ainet.lang.model.mnistMlp
import sk.ainet.lang.nn.Module
import sk.ainet.lang.nn.dsl.training
import sk.ainet.lang.nn.loss.MSELoss
import sk.ainet.lang.nn.metrics.Accuracy
import sk.ainet.lang.nn.optim.sgd
import sk.ainet.lang.nn.training.Batch
import sk.ainet.lang.nn.training.steps
import sk.ainet.lang.tensor.Shape
import sk.ainet.lang.types.FP32

/**
 * MNIST digit classifier trainer using SKaiNET training capabilities.
 *
 * Trains the sample's MLP ([mnistMlp]: 784 -> 500 -> 10, ReLU in between), the same network the
 * pretrained `mnist_mlp.gguf` fits, so [exportWeights] produces bytes the inference model loads
 * unchanged.
 */
class MnistTrainer {
    private val baseCtx = DirectCpuExecutionContext()
    private val trainCtx = DefaultGraphExecutionContext(
        baseOps = baseCtx.ops,
        phase = Phase.TRAIN,
        createTapeFactory = { _ -> DefaultGradientTape() }
    )

    private val evalCtx = DefaultGraphExecutionContext(
        baseOps = baseCtx.ops,
        phase = Phase.EVAL
    )

    private val model: Module<FP32, Float> = mnistMlp(trainCtx)

    fun getModel(): Module<FP32, Float> = model

    /**
     * The current weights as an FP32 GGUF in the layout of the shipped `mnist_mlp.gguf`
     * (`fc1.weight`, `fc1.bias`, `fc2.weight`, `fc2.bias`, `general.architecture = mnist-fc`),
     * ready for the weights repository and [sk.ainet.lang.model.loadWeightsFromBytes].
     */
    fun exportWeights(): ByteArray = exportWeightsToBytes(model, ARCHITECTURE)

    /**
     * Train the model on provided MNIST data.
     *
     * @param images List of flattened 28x28 images (784 floats each, normalized 0-1)
     * @param labels List of digit labels (0-9)
     * @param epochs Number of training epochs
     * @param batchSize Number of samples per batch
     * @param lr Learning rate
     * @return Flow of TrainingProgress updates
     */
    fun train(
        images: List<FloatArray>,
        labels: List<Int>,
        epochs: Int = 10,
        batchSize: Int = 32,
        lr: Double = 0.01
    ): Flow<TrainingProgress> = flow {
        require(images.size == labels.size) { "Images and labels must have the same size" }
        require(images.isNotEmpty()) { "Training data cannot be empty" }

        val runner = training<FP32, Float> {
            model { model }
            loss { MSELoss() }
            optimizer {
                sgd(lr = lr).apply {
                    model.trainableParameters().forEach { addParameter(it) }
                }
            }
        }

        val batches = createBatches(images, labels, batchSize)
        val accuracy = Accuracy()
        var lossSum = 0.0

        // Step by step and not `epochs(...)`, so that the UI gets a turn within an epoch where
        // training shares its thread (JS/Wasm).
        for (step in runner.steps(trainCtx, batches).take(epochs * batches.size)) {
            lossSum += step.loss
            yield()

            val (inputs, targets) = batches[step.step - 1]
            accuracy.update(model.forward(inputs, evalCtx), targets, evalCtx)
            yield()

            if (step.endsEpoch) {
                emit(TrainingProgress(
                    epoch = step.epoch,
                    loss = (lossSum / step.step).toFloat(),
                    accuracy = accuracy.compute().toFloat(),
                    isCompleted = (step.epoch == epochs)
                ))
                yield()
                lossSum = 0.0
                accuracy.reset()
            }
        }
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

    /** The data in batches: images of shape `(N, 784)` with one-hot labels of shape `(N, 10)`. */
    private fun createBatches(
        images: List<FloatArray>,
        labels: List<Int>,
        batchSize: Int
    ): List<Batch<FP32, Float>> = images.indices.chunked(batchSize) { samples ->
        val inputs = FloatArray(samples.size * 784)
        val targets = FloatArray(samples.size * 10)
        samples.forEachIndexed { row, sample ->
            images[sample].copyInto(inputs, row * 784)
            targets[row * 10 + labels[sample]] = 1f
        }
        baseCtx.fromFloatArray<FP32, Float>(Shape(samples.size, 784), FP32::class, inputs) to
            baseCtx.fromFloatArray<FP32, Float>(Shape(samples.size, 10), FP32::class, targets)
    }

    companion object {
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
