package sk.ai.net.samples.kmp.mnist.demo.training

import sk.ainet.data.mnist.MNIST
import sk.ainet.data.mnist.MNISTDataset
import sk.ainet.data.mnist.MNISTLoaderConfig

/**
 * Where the Training tab gets MNIST from.
 *
 * By default the loader of SKaiNET downloads the four files from their public address and caches
 * them. A web page cannot do that: the host sends no cross-origin header, so the browser refuses
 * the download. The web app therefore ships the files itself (see `fetchMnist` in the build file)
 * and sets [config] to its own address when it starts.
 */
object MnistData {
    var config: MNISTLoaderConfig = MNISTLoaderConfig()

    // Kept after the first load, so a second run starts at once.
    private var train: MNISTDataset? = null
    private var test: MNISTDataset? = null

    /** The 60 000 training images. */
    suspend fun train(): MNISTDataset = train ?: MNIST.loadTrain(config).also { train = it }

    /** The 10 000 test images, which a model is never trained on. */
    suspend fun test(): MNISTDataset = test ?: MNIST.loadTest(config).also { test = it }
}
