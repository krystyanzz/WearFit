# Android Health Samples (Reference Extract)

Upstream repository: https://github.com/android/health-samples

This directory contains a lightweight local reference extract of the official Google **Android Health Samples** (`.md`, `.kt`, `AndroidManifest.xml`, `build.gradle*`, and `libs.versions.toml` files; binary assets and Gradle wrapper JARs are omitted to keep the workspace clean).

## Included Samples

### 1. Health Connect (`health-connect/HealthConnectSample/`)
Official Android Health Connect sample demonstrating reading, writing, and sharing health, fitness, and wellness data using Health Connect.
- Local README: [`health-connect/HealthConnectSample/README.md`](health-connect/HealthConnectSample/README.md)
- Docs: https://developer.android.com/health-connect
- Upstream: https://github.com/android/health-samples/tree/main/health-connect/HealthConnectSample

### 2. Wear OS Health Services (`health-services/`)
Official Wear OS Health Services samples demonstrating on-board sensor usage and workout/fitness tracking on Wear OS with Jetpack Compose:
- [`health-services/README.md`](health-services/README.md) — Overview of Health Services samples
- [`health-services/ExerciseSampleCompose/`](health-services/ExerciseSampleCompose/README.md) — Active workout tracking with `ExerciseClient`
- [`health-services/MeasureDataCompose/`](health-services/MeasureDataCompose/README.md) — Real-time sensor measurement with `MeasureClient`
- [`health-services/PassiveDataCompose/`](health-services/PassiveDataCompose/README.md) — Background health data monitoring with `PassiveMonitoringClient`
- [`health-services/PassiveGoalsCompose/`](health-services/PassiveGoalsCompose/README.md) — Passive health goals monitoring
- Docs: https://developer.android.com/training/wearables/health-services
- Upstream: https://github.com/android/health-samples/tree/main/health-services

> Note: Legacy `health-platform-v1` and `recording-api-on-mobile` samples from upstream were omitted; Health Connect is recommended for new integrations.
