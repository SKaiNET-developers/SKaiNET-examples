package sk.ainet.samples.kmp.sinus.approximator

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import sk.ainet.app.samples.sinus.SinusTrainer
import sk.ainet.app.samples.sinus.TrainedSinusCalculator

/** The loss after [epoch]. Not every epoch is reported, so the epoch is kept with it. */
data class LossPoint(val epoch: Int, val loss: Float)

data class TrainingState(
    val epoch: Int = 0,
    val totalEpochs: Int = 1000,
    val currentLoss: Float = 0f,
    val lossHistory: List<LossPoint> = emptyList(),
    val isTraining: Boolean = false,
    val isCompleted: Boolean = false,
    /** Why training ended before the last epoch, or `null` when it did not. */
    val stoppedBy: String? = null
)

class SinusTrainingViewModel : ViewModel() {
    private val _trainingState = MutableStateFlow(TrainingState())
    val trainingState: StateFlow<TrainingState> = _trainingState.asStateFlow()

    private val trainer = SinusTrainer()
    val trainedCalculator = TrainedSinusCalculator(trainer.getModel())

    private val _trainedModelUpdate = MutableStateFlow(0)
    val trainedModelUpdate: StateFlow<Int> = _trainedModelUpdate.asStateFlow()

    fun startTraining() {
        if (_trainingState.value.isTraining) return

        viewModelScope.launch(Dispatchers.Default) {
            _trainingState.value = _trainingState.value.copy(
                isTraining = true,
                isCompleted = false,
                lossHistory = emptyList(),
                epoch = 0,
                currentLoss = 0f,
                stoppedBy = null
            )

            trainer.train(epochs = _trainingState.value.totalEpochs)
                .conflate()
                .collect { report ->
                    _trainingState.value = _trainingState.value.let { state ->
                        state.copy(
                            epoch = report.epoch,
                            currentLoss = report.loss.toFloat(),
                            lossHistory = state.lossHistory + LossPoint(report.epoch, report.loss.toFloat()),
                            stoppedBy = report.stoppedBy
                        )
                    }
                    _trainedModelUpdate.value++
                }

            // The end of the flow is the end of training, whether or not all epochs were needed.
            _trainingState.value = _trainingState.value.copy(isTraining = false, isCompleted = true)
        }
    }
}
