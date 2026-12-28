package sk.ainet.clean.domain.training

import kotlinx.coroutines.yield
import kotlin.random.Random

/**
 * Digit-like patterns made in the app: every class has its own strokes, moved by a pixel and
 * covered with a little noise. They stand in for MNIST, which the sample does not bundle for
 * training, so the Training tab shows the training run and not MNIST accuracy.
 */
object SyntheticDigits {

    /**
     * [numSamples] images (784 floats each, 0-1) with their labels. The same [seed] gives the same data.
     * Gives way every 50 samples, so a page stays responsive while the data is made.
     */
    suspend fun generate(numSamples: Int, seed: Int = 42): Pair<List<FloatArray>, List<Int>> {
        val images = mutableListOf<FloatArray>()
        val labels = mutableListOf<Int>()
        val random = Random(seed)

        repeat(numSamples) {
            val label = random.nextInt(10)
            val image = FloatArray(784)

            when (label) {
                0 -> drawCircle(image, random)
                1 -> drawVerticalLine(image, random)
                2 -> drawHorizontalLines(image, random)
                3 -> drawThree(image, random)
                4 -> drawFour(image, random)
                5 -> drawFive(image, random)
                6 -> drawSix(image, random)
                7 -> drawSeven(image, random)
                8 -> drawEight(image, random)
                9 -> drawNine(image, random)
            }

            // Add some noise
            for (i in image.indices) {
                image[i] = (image[i] + random.nextFloat() * 0.1f).coerceIn(0f, 1f)
            }

            images.add(image)
            labels.add(label)

            // Yield every 50 samples to keep UI responsive during generation
            if (it % 50 == 0) {
                yield()
            }
        }

        return images to labels
    }

    // Simple pattern generators for synthetic data
    private fun setPixel(image: FloatArray, x: Int, y: Int, value: Float = 1f) {
        if (x in 0..27 && y in 0..27) {
            image[y * 28 + x] = value
        }
    }

    private fun drawCircle(image: FloatArray, random: Random) {
        val cx = 14 + random.nextInt(3) - 1
        val cy = 14 + random.nextInt(3) - 1
        for (angle in 0..360 step 10) {
            val rad = angle * kotlin.math.PI / 180
            val x = (cx + 8 * kotlin.math.cos(rad)).toInt()
            val y = (cy + 8 * kotlin.math.sin(rad)).toInt()
            setPixel(image, x, y)
            setPixel(image, x + 1, y)
            setPixel(image, x, y + 1)
        }
    }

    private fun drawVerticalLine(image: FloatArray, random: Random) {
        val x = 14 + random.nextInt(3) - 1
        for (y in 4..24) {
            setPixel(image, x, y)
            setPixel(image, x + 1, y)
        }
    }

    private fun drawHorizontalLines(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (x in 6..22) {
            setPixel(image, x, 6 + offset)
            setPixel(image, x, 14 + offset)
            setPixel(image, x, 22 + offset)
        }
    }

    private fun drawThree(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (x in 8..20) {
            setPixel(image, x, 6 + offset)
            setPixel(image, x, 14 + offset)
            setPixel(image, x, 22 + offset)
        }
        for (y in 6..22) {
            setPixel(image, 20 + offset, y)
        }
    }

    private fun drawFour(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (y in 4..14) setPixel(image, 8 + offset, y)
        for (x in 8..20) setPixel(image, x, 14 + offset)
        for (y in 4..24) setPixel(image, 18 + offset, y)
    }

    private fun drawFive(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (x in 8..20) setPixel(image, x, 6 + offset)
        for (y in 6..14) setPixel(image, 8 + offset, y)
        for (x in 8..20) setPixel(image, x, 14 + offset)
        for (y in 14..22) setPixel(image, 20 + offset, y)
        for (x in 8..20) setPixel(image, x, 22 + offset)
    }

    private fun drawSix(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (y in 6..22) setPixel(image, 8 + offset, y)
        for (x in 8..20) setPixel(image, x, 6 + offset)
        for (x in 8..20) setPixel(image, x, 14 + offset)
        for (x in 8..20) setPixel(image, x, 22 + offset)
        for (y in 14..22) setPixel(image, 20 + offset, y)
    }

    private fun drawSeven(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (x in 8..20) setPixel(image, x, 6 + offset)
        for (y in 6..24) setPixel(image, 20 + offset, y)
    }

    private fun drawEight(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (y in 6..22) {
            setPixel(image, 8 + offset, y)
            setPixel(image, 20 + offset, y)
        }
        for (x in 8..20) {
            setPixel(image, x, 6 + offset)
            setPixel(image, x, 14 + offset)
            setPixel(image, x, 22 + offset)
        }
    }

    private fun drawNine(image: FloatArray, random: Random) {
        val offset = random.nextInt(3) - 1
        for (y in 6..14) setPixel(image, 8 + offset, y)
        for (x in 8..20) setPixel(image, x, 6 + offset)
        for (x in 8..20) setPixel(image, x, 14 + offset)
        for (y in 6..22) setPixel(image, 20 + offset, y)
        for (x in 8..20) setPixel(image, x, 22 + offset)
    }
}
