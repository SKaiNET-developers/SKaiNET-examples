# MNIST Demo

▶️ **[Open the live demo](https://examples.skainet.sk/mnistdemo/)** It runs in your browser, nothing to install.

Draw a digit and a neural network says which one it is. Train that network on MNIST on your own device, in the
app or in the browser, and use the trained weights at once. One Kotlin codebase for Android, desktop and the web
(Wasm), built with [SKaiNET](https://github.com/SKaiNET-developers/SKaiNET) and Compose Multiplatform.

<img src="docs/screenshots/wasm.png" alt="MNIST Demo: draw and classify a digit" width="640" />

## Run it

| Target | Command |
|---|---|
| Desktop | `./gradlew :composeApp:run` |
| Web (Wasm) | `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` |
| Android | `./gradlew :androidApp:installDebug` |

## Screens

- **Home** says what the app does and which model is active.
- **Draw** classifies a digit you draw, or one of 90 sample images, with the active model.
- **Train** trains the MLP on MNIST and shows loss, test accuracy and what the layers look like inside.
- **Settings** selects the model: the MLP (784 → 500 → 10) or the CNN. Both ship pretrained as GGUF files.

## How the code is laid out

| Module | What it holds |
|---|---|
| `shared` | Everything about models: no UI. Used by all apps and by the tests. |
| `composeApp` | The screens and view models, for desktop and the web. |
| `androidApp` | The Android activity. It shows the same `App()`. |
| `cli` | A command-line classifier over the same `shared` code. |

Inside `shared` (package `sk.ainet.clean`) the layers of a clean architecture:

- **Domain.** The ports `DigitClassifier`, `InferenceModule` and `ModelWeightsRepository`; the use cases
  `LoadModel` and `ClassifyDigit`; one classifier strategy for each model; and `MnistTrainer`.
- **Data.** `ModelWeightsRepositoryImpl` answers from a cache first, then from the files shipped with the app.
  Trained weights are put into the cache, which is how the Draw screen gets them.
- **Framework.** The adapters that run a model with SKaiNET (`MlpInferenceModuleAdapter`,
  `CnnInferenceModuleAdapter`) and `ServiceLocator`, which hands out the repository and classifiers.

The screens talk to the use cases. `DrawingScreenViewModel` asks `ServiceLocator` for a classifier of the
selected model and calls `LoadModel` and `ClassifyDigit` on it.

Every platform starts the same way: `configureMnistDemo()` wires the resources and the models, then `App()` is
shown. See `MnistDemoSetup.kt`.

```mermaid
classDiagram
    class ServiceLocator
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
    class ResourceReader {
        +suspend read(path: String): ByteArray?
    }
    class LoadModel
    class ClassifyDigit
    class DrawingScreenViewModel

    DrawingScreenViewModel --> LoadModel
    DrawingScreenViewModel --> ClassifyDigit
    LoadModel --> DigitClassifier : loadModel()
    ClassifyDigit --> DigitClassifier : classify()

    ServiceLocator --> DigitClassifierFactory : provides
    ServiceLocator --> ModelWeightsRepository : provides
    DigitClassifierFactory --> DigitClassifier : creates
    DigitClassifier --> ModelWeightsRepository : getWeights()

    ModelWeightsRepository <|.. ModelWeightsRepositoryImpl
    ModelWeightsRepositoryImpl --> ModelWeightsCacheDataSource
    ModelWeightsRepositoryImpl --> ModelWeightsLocalDataSource
    ModelWeightsLocalDataSource --> ResourceReader
```

## Training tab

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
- MNIST is about 11 MB. On Android and desktop the loader of SKaiNET downloads it on the first run and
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

## Tests of the app

`ScreensRenderTest` (`:composeApp:desktopTest`) draws every screen without a window, wired as the real app is,
and writes the pictures to `composeApp/build/screens/`. It also takes the path of the Draw screen: it loads the
shipped MLP through the use cases and expects a vertical stroke to be read as a 1.
