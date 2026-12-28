package sk.ainet.samples.kmp.sinus.approximator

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
import sk.ainet.ui.plot.*
import kotlin.math.PI

@Composable
fun SinusTrainingScreen(viewModel: SinusTrainingViewModel) {
    val trainingState by viewModel.trainingState.collectAsState()
    val trainedModelUpdate by viewModel.trainedModelUpdate.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Model Training",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "A small neural network learns the curve sin(x) from examples.",
            style = MaterialTheme.typography.bodyMedium
        )

        Button(
            onClick = { viewModel.startTraining() },
            enabled = !trainingState.isTraining,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    trainingState.isTraining -> "Training..."
                    trainingState.isCompleted -> "Train Further"
                    else -> "Start Training"
                }
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(statusOf(trainingState), style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(
                    // A run that ended early is finished too, so the bar is full.
                    progress = {
                        if (trainingState.isCompleted) 1f else trainingState.epoch.toFloat() / trainingState.totalEpochs
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (trainingState.stoppedBy != null) {
                    Text(
                        "Training ended early, because the error had stopped getting smaller.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                trainingState.validationLoss?.let { validationLoss ->
                    Text(
                        "Error on points between the training points: ${rounded(validationLoss)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                trainingState.bestEpoch?.let { bestEpoch ->
                    Text(
                        "The model keeps the weights of epoch $bestEpoch, where that error was lowest.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (trainingState.lossHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Error per epoch (lower is better), now ${rounded(trainingState.currentLoss)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    LossVisualization(
                        lossHistory = trainingState.lossHistory,
                        lastEpoch = if (trainingState.isCompleted) trainingState.epoch else trainingState.totalEpochs,
                        modifier = Modifier.fillMaxWidth().height(150.dp)
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("What the model has learned", style = MaterialTheme.typography.titleMedium)
                val learned = remember(trainedModelUpdate) { curve(viewModel.trainedCalculator::calculate) }
                LearnedCurve(learned, modifier = Modifier.height(200.dp).fillMaxWidth())
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(12.dp).background(targetColor))
                    Text("sin(x)", style = MaterialTheme.typography.bodySmall)
                    Box(modifier = Modifier.size(12.dp).background(learnedColor))
                    Text("Model", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private val targetColor = Color.Gray
private val learnedColor = Color(0xFF4CAF50)

private fun statusOf(state: TrainingState): String = when {
    state.isTraining -> "Epoch ${state.epoch} of ${state.totalEpochs}"
    state.isCompleted -> "Finished after ${state.epoch} epochs"
    else -> "Not trained yet"
}

private fun rounded(loss: Float): String = (kotlin.math.round(loss * 100000.0) / 100000.0).toString()

/** [function] at 21 points between 0 and pi/2, the range the model is trained on. */
private fun curve(function: (Float) -> Float): List<DataPoint> = List(21) { i ->
    val x = i / 20f * (PI.toFloat() / 2f)
    DataPoint(x, function(x))
}

/** The sine and the curve of the model in one plot. */
@Composable
private fun LearnedCurve(learned: List<DataPoint>, modifier: Modifier = Modifier) {
    val target = remember { curve { kotlin.math.sin(it) } }
    LinePlot(
        series = listOf(DataSeries(target, targetColor), DataSeries(learned, learnedColor)),
        modifier = modifier,
        // A new model can be outside 0..1.
        bounds = PlotBounds(
            0f,
            PI.toFloat() / 2f,
            minOf(0f, learned.minOf { it.y }),
            maxOf(1f, learned.maxOf { it.y })
        ),
        padding = PlotPadding(left = 40f, right = 10f, top = 10f, bottom = 25f),
        xAxis = AxisConfig(
            tickCount = 3,
            labelFormatter = { x -> if (x < 0.1f) "0" else if (x < 1f) "π/4" else "π/2" }
        ),
        yAxis = AxisConfig(
            tickCount = 3,
            labelFormatter = { y -> (kotlin.math.round(y * 10f) / 10f).toString() }
        )
    )
}
