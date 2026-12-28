This is a Kotlin Multiplatform project targeting Android, iOS, Web, Desktop, Server.

Clean architecture overview (MNIST demo)
- Presentation (UI/ViewModel): Compose screens and view models. UI talks only to use cases, not to model types or storage.
- Domain (Entities + Use Cases + Ports):
  - Entities: image and model identifiers used by the demo (for example, ModelId).
  - Use cases: LoadModel and ClassifyDigit orchestrate model loading and classification.
  - Ports (interfaces): DigitClassifier, ModelWeightsRepository.
- Data (Repositories + Data Sources): ModelWeightsRepositoryImpl composes cache and local resource readers to provide model weights.
- Framework/DI (Platform Adapters): expect/actual ResourceReader and a lightweight ServiceLocator for wiring dependencies.

Simple class diagram (Mermaid)

```mermaid
classDiagram
    class ServiceLocator
    class ModelId

    class DigitClassifierFactory {
        +create(modelId: ModelId): DigitClassifier
    }

    class DigitClassifier {
        +suspend loadModel(modelId: ModelId)
        +classify(image): Int
    }

    class ModelWeightsRepository {
        +suspend getWeights(modelId: ModelId): ByteArray
    }

    class ModelWeightsRepositoryImpl
    class ModelWeightsCacheDataSource
    class ModelWeightsLocalDataSource
    class ResourceReader {
        +suspend read(path: String): ByteArray?
    }

    class LoadModel
    class ClassifyDigit

    ServiceLocator --> DigitClassifierFactory : provides
    ServiceLocator --> ModelWeightsRepository : provides
    DigitClassifierFactory --> DigitClassifier : creates

    LoadModel --> ModelWeightsRepository : getWeights()
    LoadModel --> DigitClassifier : loadModel()
    ClassifyDigit --> DigitClassifier : classify()

    ModelWeightsRepository <|.. ModelWeightsRepositoryImpl
    ModelWeightsRepositoryImpl --> ModelWeightsCacheDataSource
    ModelWeightsRepositoryImpl --> ModelWeightsLocalDataSource
    ModelWeightsLocalDataSource --> ResourceReader
```

Entry points for developers
- ServiceLocator: central place to wire platform resources and obtain a classifier.
  - Configure once at app startup: ServiceLocator.configure(resourceReader, digitClassifierFactory)
  - Get a classifier by model id: ServiceLocator.provideDigitClassifier(modelId)
- Use cases:
  - LoadModel(modelWeightsRepository, digitClassifier).invoke(modelId)
  - ClassifyDigit(digitClassifier).invoke(image)

See also
- PRD-clean.md describes the architecture in detail, design goals, and boundaries between layers.
- clean-task.md tracks the implementation checklist and testing/migration items.

* `/composeApp` is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - `commonMain` is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    `iosMain` would be the right folder for such calls.

* `/iosApp` contains iOS applications. Even if you’re sharing your UI with Compose Multiplatform, 
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* `/server` is for the Ktor server application.

* `/shared` is for the code that will be shared between all targets in the project.
  The most important subfolder is `commonMain`. If preferred, you can add code to the platform-specific folders here too.


Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform/#compose-multiplatform),
[Kotlin/Wasm](https://kotl.in/wasm/)…

We would appreciate your feedback on Compose/Web and Kotlin/Wasm in the public Slack channel [#compose-web](https://slack-chats.kotlinlang.org/c/compose-web).
If you face any issues, please report them on [GitHub](https://github.com/JetBrains/compose-multiplatform/issues).

You can open the web application by running the `:composeApp:wasmJsBrowserDevelopmentRun` Gradle task.

Training tab
- Trains the sample's MLP (784 → 500 → 10, the network `mnist_mlp.gguf` fits) on MNIST, on the device:
  cross-entropy, Adam with 0.001, batches of 64. After every epoch the model reads the 10 000 test images,
  which it is never trained on.

  | Training images | Epochs | Test accuracy | Time of the run |
  |---|---|---|---|
  | 10 000 (the default) | 3 | 93.7 % | 5 s on the JVM |
  | 60 000 | 1 | 95.2 % | |
  | 60 000 | 3 | 97.0 % | 39 s on the JVM for five epochs |

  Measured with seed 42 on an Apple M-series laptop. As Wasm in headless Chrome the default run gives the
  same 93.7 %; one epoch of it, with reading the test images, took 6 s there. The app does not set a seed,
  so its numbers differ a little.
- MNIST is about 11 MB. On Android, iOS and desktop the loader of SKaiNET downloads it on the first run and
  caches it. A web page cannot do that, because the host of MNIST sends no cross-origin header. The web
  build therefore fetches the four files (`fetchMnist` in `composeApp/build.gradle.kts`) and serves them
  with the app from `mnist/`.
- The run in `MnistTrainer.train` is SKaiNET's training API, one line for each piece:
  - `stepFlow` runs the steps as a flow that gives way after every step, so the page stays responsive in the
    browser, where training shares one thread with the page;
  - `Watch` reports what the model looks like inside: gradients, weights and update ratio of every layer,
    with histograms. The card "Inside the model" shows them while the run goes on;
  - `stopWhen` ends the run at the step where a weight or a gradient is no longer a finite number;
  - `epochs` with `evaluateYielding` adds the loss and the accuracy on the test images to every epoch;
  - `BestCheckpoint` keeps the weights of the epoch with the lowest test loss, and they are put back
    when the run ends. With all 60 000 images and five epochs that is epoch 3, not the last one;
  - `untilNoImprovement` ends the run when the test loss has not improved for 3 epochs.
- Tests of the run:
  - `MnistAccuracyJvmTest` (`:shared:jvmTest`) runs the default run on MNIST and expects more than 92 %;
  - `MnistInBrowserTest` (`:shared:wasmJsBrowserTest`) does the same in headless Chrome as Wasm, with the
    files served the way the web app serves them;
  - `MnistTrainingRunTest` (all targets, no download) checks the reports, the best epoch and the watched layers.
- When a run completes, the trained weights are written as an FP32 GGUF (`GGUFWriter`) into the weights
  repository and the MLP is marked *Custom Trained*; the Draw screen reloads the MLP from those bytes.
  Select the MLP there to use them. "Restore pretrained MLP weights" drops them and the shipped file is
  used again. The CNN ships pretrained only.
- `MnistTrainerRoundTripTest` (`:shared:jvmTest`, `:shared:wasmJsBrowserTest`) pins the contract: the export
  is a GGUF the sample's loader reads, every parameter round-trips bit for bit, and the inference MLP predicts
  exactly what the trainer's model predicts.
