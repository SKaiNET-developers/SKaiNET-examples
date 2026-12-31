package sk.ainet.clean.domain.usecase

import sk.ainet.clean.domain.model.ModelId
import sk.ainet.clean.domain.port.DigitClassifier

/**
 * Use case to load the weights of a model into a classifier. The classifier gets them from the
 * [sk.ainet.clean.domain.port.ModelWeightsRepository] it was created with.
 */
class LoadModel(
    private val classifier: DigitClassifier,
) {
    suspend operator fun invoke(modelId: ModelId) = classifier.loadModel(modelId)
}
