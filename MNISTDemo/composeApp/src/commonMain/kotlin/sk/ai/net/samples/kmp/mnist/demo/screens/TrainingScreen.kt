package sk.ai.net.samples.kmp.mnist.demo.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import sk.ai.net.samples.kmp.mnist.demo.training.MnistTrainingState
import sk.ai.net.samples.kmp.mnist.demo.training.MnistTrainingViewModel

import sk.ai.net.samples.kmp.mnist.demo.settings.AppSettings
import sk.ai.net.samples.kmp.mnist.demo.settings.ModelStatus
import sk.ainet.clean.domain.model.ModelId
import sk.ainet.clean.domain.training.WatchedStep
import sk.ainet.lang.tensor.TensorHistogram
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import sk.ainet.ui.plot.*

@Composable
fun ModelStatusBanner(modelId: ModelId, status: ModelStatus) {
    val modelName = if (modelId == ModelId.CNN_MNIST) "CNN (Convolutional)" else "MLP (Multi-Layer Perceptron)"
    val statusColor = if (status == ModelStatus.RETRAINED) Color(0xFF4CAF50) else Color(0xFF2196F3)
    val statusText = if (status == ModelStatus.RETRAINED) "Custom Trained" else "GGUF Pretrained"

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Target Model",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                )
                Text(
                    text = modelName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            
            Surface(
                color = statusColor.copy(alpha = 0.1f),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun TrainingScreen(viewModel: MnistTrainingViewModel) {
    val trainingState by viewModel.trainingState.collectAsState()
    val modelStatuses by AppSettings.modelStatuses.collectAsState()
    // Training always targets the MLP; the CNN ships pretrained only.
    val status = modelStatuses[ModelId.MLP_MNIST] ?: ModelStatus.PRETRAINED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Train MLP",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            // Plain ASCII: the bundled canvas font has no arrow glyph.
            text = "Trains the 784-500-10 MLP on MNIST, here on this device, and hands the weights to the " +
                "Draw screen; select the MLP there to use them. The CNN ships pretrained only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Status of the model this screen trains (same style as the Draw screen)
        ModelStatusBanner(ModelId.MLP_MNIST, status)

        // Training Configuration Card
        TrainingConfigCard(
            trainingState = trainingState,
            onStartTraining = { epochs, batchSize, lr, trainingImages ->
                viewModel.startTraining(epochs, batchSize, lr, trainingImages)
            },
            onStopTraining = { viewModel.stopTraining() }
        )

        // Progress Card
        TrainingProgressCard(trainingState)

        if (status == ModelStatus.RETRAINED && !trainingState.isTraining) {
            OutlinedButton(onClick = { viewModel.restorePretrained() }) {
                Text("Restore pretrained MLP weights")
            }
        }

        // Charts Card
        if (trainingState.lossHistory.isNotEmpty()) {
            TrainingChartsCard(trainingState)
        }

        // What the training run's Watch reports of the model
        trainingState.watched?.let { InsideTheModelCard(it) }
    }
}

@Composable
private fun TrainingConfigCard(
    trainingState: MnistTrainingState,
    onStartTraining: (epochs: Int, batchSize: Int, learningRate: Double, trainingImages: Int) -> Unit,
    onStopTraining: () -> Unit
) {
    var epochs by remember { mutableStateOf(MnistTrainingViewModel.DEFAULT_EPOCHS.toString()) }
    var batchSize by remember { mutableStateOf(MnistTrainingViewModel.DEFAULT_BATCH_SIZE.toString()) }
    var learningRate by remember { mutableStateOf(MnistTrainingViewModel.DEFAULT_LEARNING_RATE.toString()) }
    var trainingImages by remember { mutableStateOf(MnistTrainingViewModel.DEFAULT_TRAINING_IMAGES.toString()) }

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Training Configuration",
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = epochs,
                    onValueChange = { epochs = it.filter { c -> c.isDigit() } },
                    label = { Text("Epochs") },
                    modifier = Modifier.weight(1f),
                    enabled = !trainingState.isTraining,
                    singleLine = true
                )

                OutlinedTextField(
                    value = batchSize,
                    onValueChange = { batchSize = it.filter { c -> c.isDigit() } },
                    label = { Text("Batch Size") },
                    modifier = Modifier.weight(1f),
                    enabled = !trainingState.isTraining,
                    singleLine = true
                )

                OutlinedTextField(
                    value = learningRate,
                    onValueChange = { learningRate = it },
                    label = { Text("Learning Rate") },
                    modifier = Modifier.weight(1f),
                    enabled = !trainingState.isTraining,
                    singleLine = true
                )
            }

            OutlinedTextField(
                value = trainingImages,
                onValueChange = { trainingImages = it.filter { c -> c.isDigit() } },
                label = { Text("Training images (of 60000)") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !trainingState.isTraining,
                singleLine = true
            )
            Text(
                text = "Cross-entropy and Adam on MNIST. After every epoch the model reads the 10000 test images, " +
                    "which it is never trained on. With all 60000 images it reads about 97 of 100 correctly after three epochs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!trainingState.isTraining) {
                    Button(
                        onClick = {
                            val e = epochs.toIntOrNull() ?: MnistTrainingViewModel.DEFAULT_EPOCHS
                            val b = batchSize.toIntOrNull() ?: MnistTrainingViewModel.DEFAULT_BATCH_SIZE
                            val lr = learningRate.toDoubleOrNull() ?: MnistTrainingViewModel.DEFAULT_LEARNING_RATE
                            val n = trainingImages.toIntOrNull() ?: MnistTrainingViewModel.DEFAULT_TRAINING_IMAGES
                            onStartTraining(e, b, lr, n)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start Training")
                    }
                } else {
                    Button(
                        onClick = onStopTraining,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Stop Training")
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingProgressCard(trainingState: MnistTrainingState) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Progress",
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = trainingState.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    trainingState.isCompleted -> Color(0xFF4CAF50)
                    trainingState.isTraining -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )

            LinearProgressIndicator(
                progress = { trainingState.epoch.toFloat() / trainingState.totalEpochs.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Epoch: ${trainingState.epoch}/${trainingState.totalEpochs}")
                Text("Loss: ${formatFloat(trainingState.currentLoss)}")
                Text("Test loss: ${formatFloat(trainingState.currentValidationLoss)}")
                Text("Test accuracy: ${formatPercent(trainingState.currentAccuracy)}")
            }

            if (trainingState.isCompleted) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = trainingState.bestEpoch
                        ?.let { "The MLP now runs on the weights of epoch $it, the one with the lowest test loss (marked Custom Trained)." }
                        ?: "The MLP now runs on the trained weights (marked Custom Trained).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4CAF50),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TrainingChartsCard(trainingState: MnistTrainingState) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Training Metrics",
                style = MaterialTheme.typography.titleMedium
            )

            // Loss Chart
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(Color(0xFFF44336))
                    )
                    Text("Training loss", style = MaterialTheme.typography.bodySmall)
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(Color(0xFF2196F3))
                    )
                    Text("Test loss", style = MaterialTheme.typography.bodySmall)
                }
                val validationLossPoints = trainingState.validationLossHistory.mapIndexed { index, value ->
                    DataPoint(index.toFloat(), value)
                }
                val lossPoints = trainingState.lossHistory.mapIndexed { index, value ->
                    DataPoint(index.toFloat(), value)
                }
                LinePlot(
                    series = listOf(
                        DataSeries(lossPoints, color = Color(0xFFF44336)),
                        DataSeries(validationLossPoints, color = Color(0xFF2196F3)),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    padding = PlotPadding(left = 40f, right = 5f, top = 5f, bottom = 20f),
                    xAxis = AxisConfig(showLabels = false, showTicks = false),
                    yAxis = AxisConfig(tickCount = 3),
                    grid = GridConfig()
                )
            }

            // Accuracy Chart
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(Color(0xFF4CAF50))
                    )
                    Text("Test accuracy", style = MaterialTheme.typography.bodySmall)
                }
                val accuracyPoints = trainingState.accuracyHistory.mapIndexed { index, value ->
                    DataPoint(index.toFloat(), value)
                }
                LinePlot(
                    series = listOf(DataSeries(accuracyPoints, color = Color(0xFF4CAF50))),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    bounds = PlotBounds(
                        0f,
                        (trainingState.accuracyHistory.size - 1).toFloat().coerceAtLeast(1f),
                        0f,
                        1f
                    ),
                    padding = PlotPadding(left = 40f, right = 5f, top = 5f, bottom = 20f),
                    xAxis = AxisConfig(showLabels = false, showTicks = false),
                    yAxis = AxisConfig(tickCount = 3),
                    grid = GridConfig()
                )
            }
        }
    }
}

/**
 * What `Watch` reports of the model in a training step: for every parameter the spread of its
 * gradients and of its weights, the update ratio, and a histogram of each.
 */
@Composable
private fun InsideTheModelCard(watched: WatchedStep) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Inside the model", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Epoch ${watched.epoch}, step ${watched.step}. The update ratio is the size of the change " +
                    "a step made divided by the size of the parameter; around 0.001 fits, far above is too fast, " +
                    "far below the layer hardly learns.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            for (parameter in watched.parameters) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(parameter.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "gradient std ${formatScientific(parameter.gradients?.std)}   " +
                            "weight std ${formatScientific(parameter.weights?.std)}   " +
                            "update ratio ${formatScientific(parameter.updateRatio)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HistogramBars("Gradients", parameter.gradientHistogram, Color(0xFFFF9800), Modifier.weight(1f))
                        HistogramBars("Weights", parameter.weightHistogram, Color(0xFF4CAF50), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The buckets of a [TensorHistogram] as bars, the fullest bucket as high as the box. */
@Composable
private fun HistogramBars(label: String, histogram: TensorHistogram?, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        val range = histogram?.let { "${formatScientific(it.edges.first())} to ${formatScientific(it.edges.last())}" } ?: "none"
        Text("$label: $range", style = MaterialTheme.typography.labelSmall)
        Canvas(modifier = Modifier.fillMaxWidth().height(48.dp)) {
            val counts = histogram?.counts ?: return@Canvas
            val highest = counts.max().coerceAtLeast(1L).toFloat()
            val barWidth = size.width / counts.size
            counts.forEachIndexed { index, count ->
                val barHeight = size.height * count / highest
                drawRect(
                    color = color,
                    topLeft = Offset(index * barWidth, size.height - barHeight),
                    size = Size(barWidth * 0.9f, barHeight),
                )
            }
        }
    }
}

/** A number with three significant digits, such as `1.23e-3`; a dash for none. */
private fun formatScientific(value: Double?): String {
    if (value == null || !value.isFinite()) return "-"
    if (value == 0.0) return "0"
    var mantissa = kotlin.math.abs(value)
    var exponent = 0
    while (mantissa >= 10.0) { mantissa /= 10.0; exponent++ }
    while (mantissa < 1.0) { mantissa *= 10.0; exponent-- }
    var digits = kotlin.math.round(mantissa * 100).toInt()
    if (digits == 1000) { digits = 100; exponent++ }
    val sign = if (value < 0) "-" else ""
    return "$sign${digits / 100}.${(digits % 100).toString().padStart(2, '0')}e$exponent"
}

private fun formatFloat(value: Float): String {
    return try {
        val factor = 10000.0
        val rounded = kotlin.math.round(value.toDouble() * factor) / factor
        rounded.toString()
    } catch (e: Exception) {
        value.toString()
    }
}

/** A share as a percentage with one decimal, such as `97.0%`. */
private fun formatPercent(value: Float): String {
    val tenths = kotlin.math.round(value * 1000).toInt()
    return "${tenths / 10}.${tenths % 10}%"
}
