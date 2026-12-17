package org.example

import sk.ainet.context.DirectCpuExecutionContext
import sk.ainet.context.ExecutionContext
import sk.ainet.context.Phase
import sk.ainet.lang.graph.DefaultGradientTape
import sk.ainet.lang.graph.DefaultGraphExecutionContext
import sk.ainet.lang.nn.dsl.sequential
import sk.ainet.lang.nn.dsl.training
import sk.ainet.lang.nn.loss.CategoricalCrossEntropyLoss
import sk.ainet.lang.nn.metrics.Accuracy
import sk.ainet.lang.nn.optim.adam
import sk.ainet.lang.nn.training.Batch
import sk.ainet.lang.nn.training.epochs
import sk.ainet.lang.nn.training.evaluate
import sk.ainet.lang.tensor.Shape
import sk.ainet.lang.tensor.Tensor
import sk.ainet.lang.tensor.relu
import sk.ainet.lang.tensor.softmax
import sk.ainet.lang.types.FP32
import java.io.BufferedReader
import java.io.InputStreamReader

const val EPOCHS = 100

fun main() {

    val baseCtx = DirectCpuExecutionContext()

    val (features, labels) = loadKaggleCsv("Iris.csv")
    val split = test_train_split(baseCtx, features, labels, testRatio = 0.2f)
    val numClasses = labels[0].size

    println("X_train shape: ${split.X_train.shape}")
    println("X_test shape:  ${split.X_test.shape}")
    println("Y_train shape: ${split.Y_train.shape}")
    println("Y_test shape:  ${split.Y_test.shape}")

    val trainCtx = DefaultGraphExecutionContext(
        baseOps = baseCtx.ops,
        phase = Phase.TRAIN,
        createTapeFactory = { _ -> DefaultGradientTape() }
    )

    val model = sequential<FP32, Float>(trainCtx) {
        input(4)
        dense(8, "hidden") { weights { randn(std = 0.1f) } }
        activation { it.relu() }
        dense(numClasses, "output") { weights { randn(std = 0.1f) } }
        activation { it.softmax() }
    }

    val runner = training<FP32, Float> {
        model { model }
        loss { CategoricalCrossEntropyLoss() }
        optimizer {
            adam().apply {
                model.trainableParameters().forEach { addParameter(it) }
            }
        }
    }

    println("Training...")
    // One sample per step, as the batches of an epoch.
    val samples = samplesOf(trainCtx, split.X_train, split.Y_train)
    val finalLoss = runner.epochs(trainCtx, samples)
        .take(EPOCHS)
        .onEach { if (it.epoch % 10 == 0 || it.epoch == 1) println("Epoch ${it.epoch}, Loss: ${it.loss}") }
        .last()
        .loss
    println("Final Loss: $finalLoss")

    println("Eval...")
    val evaluation = runner.evaluate(trainCtx, listOf(split.X_test to split.Y_test), listOf(Accuracy()))
    println("Test Accuracy: ${evaluation.metrics.getValue("accuracy") * 100}%")
}

/** The rows of [X] and [y], each as a batch with one sample. */
fun samplesOf(
    ctx: ExecutionContext,
    X: Tensor<FP32, Float>,
    y: Tensor<FP32, Float>
): List<Batch<FP32, Float>> {
    fun row(tensor: Tensor<FP32, Float>, i: Int): Tensor<FP32, Float> {
        val size = tensor.shape.dimensions[1]
        return ctx.fromFloatArray(Shape(1, size), FP32::class, FloatArray(size) { tensor.data[i, it] })
    }
    return List(X.shape.dimensions[0]) { row(X, it) to row(y, it) }
}

fun loadKaggleCsv(resourcePath: String): Pair<List<FloatArray>, List<FloatArray>> {
    val stream = object {}.javaClass.classLoader.getResourceAsStream(resourcePath)
        ?: error("Resource not found: $resourcePath")

    val lines = BufferedReader(InputStreamReader(stream)).use { reader ->
        reader.readLines()
    }.drop(1).shuffled()

    val featureList = mutableListOf<FloatArray>()
    val labelList = mutableListOf<FloatArray>()

    for (line in lines) {
        if (line.isBlank()) continue
        val attributes = line.split(",")

        featureList.add(
            floatArrayOf(
                attributes[1].toFloat(),
                attributes[2].toFloat(),
                attributes[3].toFloat(),
                attributes[4].toFloat()
            )
        )

        val labelOneHot = when (attributes[5].trim()) {
            "Iris-setosa" -> labelToOneHot(0)
            "Iris-versicolor" -> labelToOneHot(1)
            "Iris-virginica" -> labelToOneHot(2)
            else -> labelToOneHot(0)
        }
        labelList.add(labelOneHot)
    }

    return Pair(featureList, labelList)
}

data class TestTrainSplit(
    val X_train: Tensor<FP32, Float>,
    val X_test: Tensor<FP32, Float>,
    val Y_train: Tensor<FP32, Float>,
    val Y_test: Tensor<FP32, Float>
)

fun test_train_split(
    baseCtx: DirectCpuExecutionContext,
    X: List<FloatArray>,
    y: List<FloatArray>,
    testRatio: Float = 0.1f
): TestTrainSplit {
    require(X.size == y.size) { "X and y must have the same size" }
    require(testRatio in 0.0f..1.0f) { "testRatio must be in betwen 0.0 and 1.0" }

    val testSize = (X.size * testRatio).toInt()
    val trainSize = X.size - testSize

    val X_train = X.take(trainSize)
    val X_test = X.drop(trainSize)
    val y_train = y.take(trainSize)
    val y_test = y.drop(trainSize)

    val numFeatures = X[0].size
    val numClasses = y[0].size

    val X_train_tensor = baseCtx.fromFloatArray<FP32, Float>(
        Shape(trainSize, numFeatures), FP32::class, X_train.flatMap { it.toList() }.toFloatArray()
    )
    val X_test_tensor = baseCtx.fromFloatArray<FP32, Float>(
        Shape(testSize, numFeatures), FP32::class, X_test.flatMap { it.toList() }.toFloatArray()
    )
    val y_train_tensor = baseCtx.fromFloatArray<FP32, Float>(
        Shape(trainSize, numClasses), FP32::class, y_train.flatMap { it.toList() }.toFloatArray()
    )
    val y_test_tensor = baseCtx.fromFloatArray<FP32, Float>(
        Shape(testSize, numClasses), FP32::class, y_test.flatMap { it.toList() }.toFloatArray()
    )

    return TestTrainSplit(X_train_tensor, X_test_tensor, y_train_tensor, y_test_tensor)
}

fun labelToOneHot(classIndex: Int, numClasses: Int = 3): FloatArray {
    val oneHot = FloatArray(numClasses) { 0.0f }
    oneHot[classIndex] = 1.0f
    return oneHot
}
