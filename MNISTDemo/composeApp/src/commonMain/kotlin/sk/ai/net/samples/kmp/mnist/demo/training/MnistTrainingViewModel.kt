package sk.ai.net.samples.kmp.mnist.demo.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.ainet.clean.domain.training.MnistTrainer
import sk.ainet.data.mnist.MNISTDataset
import kotlin.coroutines.cancellation.CancellationException
import sk.ainet.clean.domain.training.WatchedStep
import sk.ai.net.samples.kmp.mnist.demo.settings.AppSettings
import sk.ai.net.samples.kmp.mnist.demo.settings.ModelStatus
import sk.ainet.clean.domain.model.ModelId

import sk.ainet.clean.di.ServiceLocator

data class MnistTrainingState(
    val epoch: Int = 0,
    val totalEpochs: Int = 3,
    val currentLoss: Float = 0f,
    val currentValidationLoss: Float = 0f,
    val currentAccuracy: Float = 0f,
    val bestEpoch: Int? = null,
    /** Why the run ended before the last epoch, or `null` when it ran to the end. */
    val stoppedBy: String? = null,
    /** The newest look inside the model: gradients, weights and update ratio of every layer. */
    val watched: WatchedStep? = null,
    val lossHistory: List<Float> = emptyList(),
    val validationLossHistory: List<Float> = emptyList(),
    val accuracyHistory: List<Float> = emptyList(),
    val isTraining: Boolean = false,
    val isCompleted: Boolean = false,
    val statusMessage: String = "Ready to train"
)

class MnistTrainingViewModel : ViewModel() {
    private val _trainingState = MutableStateFlow(MnistTrainingState())
    val trainingState: StateFlow<MnistTrainingState> = _trainingState.asStateFlow()

    // Counter to notify UI of model updates
    private val _modelUpdateCounter = MutableStateFlow(0)
    val modelUpdateCounter: StateFlow<Int> = _modelUpdateCounter.asStateFlow()

    private val trainer = MnistTrainer()
    private var trainingJob: Job? = null

    init {
        // What the trainer's Watch sees inside the model, for the "Inside the model" card.
        viewModelScope.launch {
            trainer.watched.collect { step -> _trainingState.update { it.copy(watched = step) } }
        }
    }

    val isTraining: StateFlow<Boolean> = MutableStateFlow(false).apply {
        viewModelScope.launch {
            _trainingState.collect { state ->
                value = state.isTraining
            }
        }
    }.asStateFlow()

    /**
     * Trains on the first [trainingImages] images of MNIST and validates after every epoch on the
     * 10 000 test images, which the model is never trained on.
     */
    fun startTraining(
        epochs: Int = DEFAULT_EPOCHS,
        batchSize: Int = DEFAULT_BATCH_SIZE,
        learningRate: Double = DEFAULT_LEARNING_RATE,
        trainingImages: Int = DEFAULT_TRAINING_IMAGES,
    ) {
        if (trainingState.value.isTraining) return

        trainingJob = viewModelScope.launch(Dispatchers.Default) {
            _trainingState.update {
                it.copy(
                    isTraining = true,
                    isCompleted = false,
                    lossHistory = emptyList(),
                    validationLossHistory = emptyList(),
                    accuracyHistory = emptyList(),
                    bestEpoch = null,
                    stoppedBy = null,
                    watched = null,
                    currentValidationLoss = 0f,
                    epoch = 0,
                    currentLoss = 0f,
                    currentAccuracy = 0f,
                    totalEpochs = epochs,
                    statusMessage = "Loading MNIST (the first time downloads about 11 MB)..."
                )
            }

            val train: MNISTDataset
            val test: MNISTDataset
            try {
                train = MnistData.train()
                test = MnistData.test()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _trainingState.update {
                    it.copy(isTraining = false, statusMessage = "MNIST could not be loaded: ${e.message ?: e::class.simpleName}")
                }
                return@launch
            }

            val used = trainingImages.coerceIn(1, train.images.size)
            _trainingState.update {
                it.copy(statusMessage = "Training on $used images...")
            }

            trainer.train(
                train = MNISTDataset(train.images.subList(0, used)),
                validation = test,
                epochs = epochs,
                batchSize = batchSize,
                lr = learningRate,
            )
                .conflate()
                .collect { report ->
                    val validation = report.validation
                    val validationLoss = validation?.loss?.toFloat() ?: 0f
                    val accuracy = validation?.metrics?.get(MnistTrainer.ACCURACY)?.toFloat() ?: 0f
                    _trainingState.update { state ->
                        state.copy(
                            epoch = report.epoch,
                            currentLoss = report.loss.toFloat(),
                            currentValidationLoss = validationLoss,
                            currentAccuracy = accuracy,
                            lossHistory = state.lossHistory + report.loss.toFloat(),
                            validationLossHistory = state.validationLossHistory + validationLoss,
                            accuracyHistory = state.accuracyHistory + accuracy,
                            stoppedBy = report.stoppedBy,
                            statusMessage = "Epoch ${report.epoch}/${state.totalEpochs}"
                        )
                    }
                    _modelUpdateCounter.update { it + 1 }
                }

            // The run is over and the trainer holds the weights of its best epoch.
            // The trainer trains the MLP, whatever model the Draw screen has selected.
            // Store its weights first, then flip the status: the Draw screen reloads
            // on the status change and must find the new GGUF in the repository.
            val weights = trainer.exportWeights()
            ServiceLocator.modelWeightsRepository.putWeights(ModelId.MLP_MNIST, weights)
            AppSettings.setModelStatus(ModelId.MLP_MNIST, ModelStatus.RETRAINED)

            _trainingState.update { state ->
                state.copy(
                    isCompleted = true,
                    isTraining = false,
                    bestEpoch = trainer.bestEpoch,
                    statusMessage = state.stoppedBy?.let { "Training ended after epoch ${state.epoch}: $it" } ?: "Training completed!"
                )
            }
            _modelUpdateCounter.update { it + 1 }
        }
    }

    /**
     * Drops the trained MLP weights from the repository so the shipped `mnist_mlp.gguf` is used
     * again, and marks the MLP as pretrained; the Draw screen reloads on the status change.
     */
    fun restorePretrained() {
        viewModelScope.launch {
            ServiceLocator.modelWeightsRepository.clearWeights(ModelId.MLP_MNIST)
            AppSettings.setModelStatus(ModelId.MLP_MNIST, ModelStatus.PRETRAINED)
            _trainingState.update {
                it.copy(isCompleted = false, statusMessage = "Pretrained MLP weights restored")
            }
        }
    }

    fun stopTraining() {
        trainingJob?.cancel()
        trainingJob = null
        _trainingState.value = _trainingState.value.copy(
            isTraining = false,
            statusMessage = "Training stopped"
        )
    }

    /**
     * Predict a digit from a flattened 28x28 image.
     */
    fun predict(image: FloatArray): Int {
        return trainer.predict(image)
    }

    companion object {
        const val DEFAULT_EPOCHS = 3
        const val DEFAULT_BATCH_SIZE = 64
        const val DEFAULT_LEARNING_RATE = 0.001

        /** A sixth of MNIST: enough for about 93 of 100 test images after three epochs, and quick in a browser. */
        const val DEFAULT_TRAINING_IMAGES = 10_000
    }
}
