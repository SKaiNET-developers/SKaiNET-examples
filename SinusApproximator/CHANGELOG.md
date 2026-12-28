# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed
- Update to SKaiNET 1.0.0-beta01, Kotlin 2.5.0 and Compose Multiplatform 1.13.0. Android compiles against API 37.1.
- Training uses the run API of SKaiNET (`epochs`, `untilNoImprovement`) and reports `EpochReport`. It can end before
  the last epoch when the loss stops improving, and the Training screen shows the reason.

- Training validates on points between the training points, keeps the weights of the epoch with the lowest
  validation error (`BestCheckpoint`) and ends early on that error. The screen shows the validation error and
  the epoch that was kept. The run is `epochFlow`, which gives way to the page by itself.
- The default learning rate is 0.01 (was 0.001). With seed 42 the validation error after training is 0.0002
  (was 0.004).
- `SinusTrainer(seed)` gives the same initial weights every time.

### Removed
- `TrainingProgress` and the unused `sinusTraining()`.
- `SinusBenchmark.kt`. Nothing called it, and SKaiNET 1.0.0-beta01 removed the benchmark package it used.

## [0.60.0] - 2026-10-16

### Changed
- Update to SKaiNET 0.60.0 from Maven Central (Kotlin stays at 2.4.10; the 0.60.0 klibs are built with 2.4.20 and load fine).

## [0.40.1] - 2026-08-12

### Changed
- Update to SKaiNET 0.40.1 from Maven Central.
- Bump Kotlin to 2.4.10 to match the compiler SKaiNET's 0.40.1 klibs are built with.

## [0.34.0] - 2026-07-07

### Changed
- Update to SKaiNET 0.34.0 from Maven Central.
- Align Compose Multiplatform to 1.10.1 to match the shared `:skainet-ui`
  design system (prevents a Skiko `UnsatisfiedLinkError` at first render on
  desktop macOS/Metal).

## [0.6.1]

### Added
- Initial implementation of training into the sample.
- Loss values visualization in time during training.
- Model visualization in a separate screen tab.

### Changed
- Improved UI and visualization.
- Refactored training logic into a separate class.
- Upgraded to Compose Multiplatform 1.10.0.
- Fixed frozen UI on Wasm builds.

## [0.5.0] - 2025-12-04

### Changed
- Update to latest SKaiNET 0.5.0.

## [0.4.0] - 2025-12-04

### Changed
- Update to SKaiNET 0.4.0.
