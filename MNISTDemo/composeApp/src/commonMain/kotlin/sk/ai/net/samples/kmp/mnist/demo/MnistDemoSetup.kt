package sk.ai.net.samples.kmp.mnist.demo

import mnistdemo.composeapp.generated.resources.Res
import sk.ainet.clean.data.io.ResourceReader
import sk.ainet.clean.di.ServiceLocator
import sk.ainet.clean.domain.factory.DigitClassifierFactoryImpl
import sk.ainet.clean.framework.inference.CnnInferenceModuleAdapter
import sk.ainet.clean.framework.inference.MlpInferenceModuleAdapter

/**
 * Wires the demo once, before [App] is shown: the shipped model files are read from the Compose
 * resources, and the two classifiers get their weights from the repository. Android, desktop and
 * the web page all call this, so they cannot drift apart.
 */
fun configureMnistDemo() {
    val resources = object : ResourceReader {
        override suspend fun read(path: String): ByteArray? = try {
            Res.readBytes(path)
        } catch (e: Exception) {
            null
        }
    }
    ServiceLocator.configure(
        resourceReader = resources,
        digitClassifierFactory = DigitClassifierFactoryImpl(
            repositoryProvider = { ServiceLocator.modelWeightsRepository },
            cnnModuleProvider = { CnnInferenceModuleAdapter.create() },
            mlpModuleProvider = { MlpInferenceModuleAdapter.create() },
        ),
    )
}
