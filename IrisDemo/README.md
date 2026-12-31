# Iris Classifier

The smallest training loop in this repository: one `main` function, no app around it.

It loads the Iris dataset, splits it into a training and a test part, trains a two-layer dense
network from the `sequential` DSL with categorical cross-entropy and Adam, and prints the loss
and the test accuracy.

```bash
./gradlew run
```

The output ends like this:

```text
Epoch 100, Loss: 0.6291525572538376
Final Loss: 0.6291525572538376
Eval...
Test Accuracy: 100.0%
```

The split is shuffled without a fixed seed, so the numbers differ from run to run.

All the code is in [`src/main/kotlin/Main.kt`](src/main/kotlin/Main.kt). It needs a JDK 21.
