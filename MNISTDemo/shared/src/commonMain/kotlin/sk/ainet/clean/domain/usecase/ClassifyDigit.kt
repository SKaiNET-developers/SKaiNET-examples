package sk.ainet.clean.domain.usecase

import sk.ainet.clean.data.image.GrayScale28To28Image
import sk.ainet.clean.domain.port.DigitClassifier

/** Use case to classify a 28 x 28 grey image: returns the digit, 0 to 9. */
class ClassifyDigit(
    private val classifier: DigitClassifier
) {
    operator fun invoke(image: GrayScale28To28Image): Int = classifier.classify(image)
}
