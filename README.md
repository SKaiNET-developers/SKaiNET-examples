# SKaiNET Examples

Sample applications built with [**SKaiNET**](https://github.com/SKaiNET-developers/SKaiNET),
the Kotlin Multiplatform AI framework. Nine of the twelve examples have a web version that
runs in your browser, with no install and no server: the model trains or answers on your
own device. Start there, then follow the link to the code behind the demo.

**All live demos: [examples.skainet.sk](https://examples.skainet.sk/)**

> [!IMPORTANT]
> **About the name**
>
> “SKaiNET” is a **working project name** chosen early in the project’s life as part of a personal learning and experimentation effort, before any trademark considerations were known.
>
> The name is **not intended to reference, infringe, or imply association with any existing trademarks, companies, or products**. It is not a commercial brand and is **not claimed or assignable** to any company or organization that contributors may be affiliated with.
>
> If a naming conflict arises, the project name may be changed in the future.

## Where each example runs

One Kotlin codebase per example. The web column opens the deployed page.

| Example | Web (Wasm) | Desktop (JVM) | Android | iOS | Command line |
|---|---|---|---|---|---|
| [Sinus Approximator](SinusApproximator/) | [live demo](https://examples.skainet.sk/sinusapproximator/) | ✓ | ✓ | ✓ | – |
| [MNIST Demo](MNISTDemo/) | [live demo](https://examples.skainet.sk/mnistdemo/) | ✓ | ✓ | – | ✓ |
| [GloVe Embeddings](GloVeEmbeddings/) | [live demo](https://examples.skainet.sk/gloveembeddings/) | ✓ | ✓ | framework ¹ | ✓ |
| [Tiny Transformer](TinyTransformer/) | [live demo](https://examples.skainet.sk/tinytransformer/) | ✓ | ✓ | ✓ | – |
| [TDA Lab](TDALab/) | [live demo](https://examples.skainet.sk/tdalab/) | ✓ | ✓ | framework ¹ | ✓ |
| [Kernel Race](KernelRace/) | [live demo](https://examples.skainet.sk/kernelrace/) | ✓ | ✓ | ✓ ² | – |
| [Semantic Emoji Filter](SemanticEmojiFilter/) | [live demo](https://examples.skainet.sk/semanticemojifilter/) | ✓ | ✓ | – | ✓ |
| [LayaMoE](LayaMoE/) | [live demo](https://examples.skainet.sk/layamoe/) | ✓ | ✓ | – | ✓ |
| [Kllama Demo](KllamaDemo/) | [live demo](https://examples.skainet.sk/kllamademo/) | ✓ | ✓ | ✓ | – |
| [MNIST Java Demo](MnistJavaDemo/) | – | – | – | – | ✓ |
| [Vision Demo](VisionDemo/) | – | – | ✓ | – | – |
| [Iris Classifier](IrisDemo/) | – | – | – | – | ✓ |

¹ The iOS targets build a framework on macOS. The example has no Xcode project.
² The Xcode project was written without access to Xcode. See the example's README.

The live site is built when a release is tagged, so a demo can be older than the code on
`develop`.

## Where to start

| Step | Example | What you learn | What you need |
|---|---|---|---|
| 1. Train a small model | [Sinus Approximator](SinusApproximator/) | Define a network with the DSL, train it, keep the best epoch | A browser |
| 2. Train on a real dataset | [MNIST Demo](MNISTDemo/) | A dataset, validation, early stopping, saving weights as GGUF | A browser. Training downloads MNIST |
| 3. The same loop without an app | [Iris Classifier](IrisDemo/) | The whole training loop in one `main` | A JDK |
| 4. Tensors without a network | [GloVe Embeddings](GloVeEmbeddings/), [TDA Lab](TDALab/) | Vector arithmetic and a distance matrix as tensor expressions | A browser |
| 5. Build a transformer | [Tiny Transformer](TinyTransformer/) | Embeddings, causal self-attention and next-word prediction from the core DSL | A browser |
| 6. Load a pretrained model | [Semantic Emoji Filter](SemanticEmojiFilter/), [LayaMoE](LayaMoE/) | Loading a checkpoint, embeddings, typed decisions | A browser. Models of 92 MB to 1.05 GB download or come with the page |
| 7. Run a language model | [Kernel Race](KernelRace/), [Kllama Demo](KllamaDemo/) | Loading a GGUF model, generating text, the kernels behind it | A browser. Models of about 145 MB and 400 MB come with the page |
| 8. Call it from Java | [MNIST Java Demo](MnistJavaDemo/) | The Java API of SKaiNET | Java 21 |
| 9. Deploy a compiled model | [Vision Demo](VisionDemo/) | A cartridge compiled through IREE on a phone's GPU | An Android phone and a local model pack |

Each example folder has its own `README.md` with build and run instructions.

## Examples

### 🌊 Sinus Approximator

▶️ **[Open the live demo](https://examples.skainet.sk/sinusapproximator/)**

A tiny neural network that learns to approximate `sin(x)` — and you can **train it
live in the app**. Visualises the target curve, the model's prediction, and the
network architecture. One Kotlin codebase running on Android, iOS, Desktop (JVM)
and WebAssembly.

<img src="SinusApproximator/docs/screenshots/jvm.png" alt="Sinus Approximator — in-app training screen" width="640" />

📂 [`SinusApproximator/`](SinusApproximator/) · code: [`SinusTrainer.kt`](SinusApproximator/shared/src/commonMain/kotlin/sk/ainet/app/samples/sinus/SinusTrainer.kt) · Web · Desktop · Android · iOS

---

### ✏️ MNIST Demo

▶️ **[Open the live demo](https://examples.skainet.sk/mnistdemo/)**

Handwritten-digit recognition: draw a digit and a neural network classifies it on
the spot. A clean-architecture Compose Multiplatform app with two pretrained GGUF
models, an MLP and a CNN. The MLP can be trained on MNIST in the app, also in the browser.

<img src="MNISTDemo/docs/screenshots/wasm.png" alt="MNIST Demo — draw and classify a digit" width="640" />

📂 [`MNISTDemo/`](MNISTDemo/) · code: [`MnistTrainer.kt`](MNISTDemo/shared/src/commonMain/kotlin/sk/ainet/clean/domain/training/MnistTrainer.kt) · Web · Desktop · Android · command line

---

### 🔤 GloVe Embeddings

▶️ **[Open the live demo](https://examples.skainet.sk/gloveembeddings/)**

Word-vector arithmetic and nearest-neighbour search over pretrained GloVe
embeddings — `king - man + woman ≈ queen`, fully offline. A Compose Multiplatform
app that shows how SKaiNET handles plain vector data, not just neural nets.

📂 [`GloVeEmbeddings/`](GloVeEmbeddings/) · code: [`GloVeTensors.kt`](GloVeEmbeddings/glove/src/commonMain/kotlin/sk/ainet/samples/glove/GloVeTensors.kt) · Web · Desktop · Android · command line

---

### 🤏 Tiny Transformer (KI-ENNA)

▶️ **[Open the live demo](https://examples.skainet.sk/tinytransformer/)**

Train a **tiny decoder-only transformer live in the browser** — word-level
tokenizer, token + positional embeddings, single-head causal self-attention and
next-word prediction, with a live attention heatmap and loss curve. A SKaiNET
port of the German educational page
[KI-ENNA](https://statistical-thinking.de/ki-enna-transformer.html), built from
scratch with the core NN DSL (no transformers library), with an English/German
language toggle.

<img src="TinyTransformer/docs/screenshots/wasm.png" alt="Tiny Transformer — live training with attention heatmap and loss curve" width="640" />

📂 [`TinyTransformer/`](TinyTransformer/) · code: [`TinyTransformerModel.kt`](TinyTransformer/shared/src/commonMain/kotlin/sk/ainet/app/samples/tinytransformer/TinyTransformerModel.kt) · Web · Desktop · Android · iOS

---

### 🔵 TDA Lab

▶️ **[Open the live demo](https://examples.skainet.sk/tdalab/)**

Interactive **topological data analysis**: pick or paste a 2-D point cloud, grow the
Vietoris-Rips radius ε with a slider and watch edges appear, components merge and loops open
and close, with live Betti numbers, a persistence barcode and a persistence diagram. The
distance matrix is a SKaiNET tensor expression; H₀ and H₁ come from a real ℤ/2 boundary-matrix
reduction in plain Kotlin. A Kotlin Multiplatform re-implementation of
[TDA Lab](https://github.com/Starchild13/TDAProject) for Android.

📂 [`TDALab/`](TDALab/) · code: [`DistanceMatrix.kt`](TDALab/tda/src/commonMain/kotlin/sk/ainet/samples/tda/DistanceMatrix.kt) · Web · Desktop · Android · command line

---

### 🏁 Kernel Race

▶️ **[Open the live demo](https://examples.skainet.sk/kernelrace/)**

On-device LLM chat accelerated by SKaiNET's hand-written ARM NEON kernels on Android, with a
built-in **NEON vs scalar** A/B comparison — including a one-phone split-screen race. The same
Kotlin codebase also runs on Desktop and in the browser, showing the other kernel tiers SKaiNET
falls back to without NEON hardware.

<img src="KernelRace/docs/screenshots/split_race.png" alt="Kernel Race — split-screen NEON vs scalar generation" width="640" />

📂 [`KernelRace/`](KernelRace/) · code: [`LlmEngine.kt`](KernelRace/shared/src/commonMain/kotlin/sk/ainet/samples/kernelrace/engine/LlmEngine.kt) · Web · Desktop · Android · iOS

---

### 🔎 Semantic Emoji Filter

▶️ **[Open the live demo](https://examples.skainet.sk/semanticemojifilter/)**

Type what you mean, get the emoji. Every keystroke is embedded on-device with the MongoDB LEAF
retrieval encoder (23M parameters, BERT in the SKaiNET NN DSL) and ranked against a bilingual
catalog of about 200 emoji; items above a calibrated threshold move up with a confidence badge.
A second stage, the **Laya decision model**, answers a typed yes/no question per candidate
through `sk.ainet.decisions`, so 🍕 drops for "healthy things to eat" while 🥗 stays, and an
unsure model says `?` instead of guessing. On desktop and Android it loads from files; in the
browser it runs in a Web Worker on the packed Q8_0 lane after a one-time opt-in download.

<img src="SemanticEmojiFilter/docs/screenshots/grid.png" alt="Semantic Emoji Filter — matches above the threshold with vector and Laya confidence" width="640" />

📂 [`SemanticEmojiFilter/`](SemanticEmojiFilter/) · code: [`EmbeddingEngine.kt`](SemanticEmojiFilter/shared/src/commonMain/kotlin/sk/ainet/samples/emoji/engine/EmbeddingEngine.kt) · Web · Desktop · Android · command line

---

### 🧭 LayaMoE

▶️ **[Open the live demo](https://examples.skainet.sk/layamoe/)**

Domain experts on top of the **Laya decision model**: one shared ModernBERT-large encoder, small
expert heads fine-tuned for safety and customer-operations questions, and a router that picks one
per request — the base head answers "what kind of text is this?" and the matching expert answers
the typed `choice` / `score` / yes-no questions with its own calibration, the original head as the
fallback. A port of layaMOE (Apache-2.0) on SKaiNET-transformers' expert-head API; the CLI replays
its 108 hand-labelled cases. Desktop and Android load the 1.05 GB from a cache directory; the
browser runs it in a Web Worker on the packed Q8_0 lane and the SIMD128 sidecar.

<img src="LayaMoE/docs/screenshots/web.png" alt="LayaMoE — a routed request with per-option probabilities and the router's kinds" width="640" />

📂 [`LayaMoE/`](LayaMoE/) · code: [`MixtureService.kt`](LayaMoE/shared/src/commonMain/kotlin/sk/ainet/samples/layamoe/engine/MixtureService.kt) · Web · Desktop · Android · command line

---

### 💬 Kllama Demo

▶️ **[Open the live demo](https://examples.skainet.sk/kllamademo/)**

A Qwen3 LLM **playground in the browser** — chat, completion, translation, tool
calls, a tokenizer view and a transformer explainer that visualises attention and
residuals, all running on-device with no server and no API key.

📂 [`KllamaDemo/`](KllamaDemo/) · code: [`QwenGgufLoading.kt`](KllamaDemo/shared/src/commonMain/kotlin/sk/ainet/apps/kllama/chat/qwen/QwenGgufLoading.kt) · Web · Desktop · Android · iOS

---

### ☕ MNIST Java Demo

The same MNIST digit detector as a **pure-Java CLI** — proof of SKaiNET's
first-class Java interop from a Kotlin Multiplatform engine.

```text
Predicted digit: 7
Confidence: 98.3%
```

📂 [`MnistJavaDemo/`](MnistJavaDemo/) · code: [`MnistDetector.java`](MnistJavaDemo/src/main/java/sk/ainet/examples/mnist/MnistDetector.java) · command line · Java 21+

---

### 📷 Vision Demo

Live camera **object detection** from a SKaiNET cartridge: YOLOv8n (COCO, 80 classes)
compiled through IREE runs on the phone's GPU — ~57 ms per frame (≈17 fps) on a Pixel 8a —
with a glass HUD, FPS sparkline, CPU/Vulkan backend switch, capture gallery and detections
viewer. The app consumes the published `sk.ainet.cartridge` artifacts (code only); the
pack it runs is materialized locally from the
[detection blueprint](https://github.com/SKaiNET-developers/SKaiNET-cartridge-blueprints) —
the AGPL-3.0 weights never ship, and a fresh clone builds and runs pack-less.

<img src="VisionDemo/docs/screenshots/detections.png" alt="Vision Demo — detections viewer with people and vehicles boxed at a bus stop" width="640" />

📂 [`VisionDemo/`](VisionDemo/) · code: [`App.kt`](VisionDemo/composeApp/src/commonMain/kotlin/sk/ainet/samples/visiondemo/App.kt) · Android

---

### 🌸 Iris Classifier

The classic Iris dataset as the smallest possible **training loop**: a two-layer dense
network from the `sequential` DSL, categorical cross-entropy, Adam and the training
runner, with a train/test split and the test accuracy printed at the end.

📂 [`IrisDemo/`](IrisDemo/) · code: [`Main.kt`](IrisDemo/src/main/kotlin/Main.kt) · command line · JVM
