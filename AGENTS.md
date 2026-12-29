# WearFit — Project Rules for AI Agents

## Tech Stack
- **Platform:** Android native (phone first, future Wear OS companion module `:wear` for Galaxy Watch 4).
- **Language:** Kotlin 2.x.
- **UI:** Jetpack Compose + Material 3 (dark theme).
- **Persistence:** Room (SQLite) + KSP.
- **Health Integration:** Android Health Connect (`androidx.health.connect:connect-client:1.1.0`).
- **Build:** Gradle 9.3.1 Kotlin DSL (`*.gradle.kts`) with version catalog (`gradle/libs.versions.toml`), AGP 9.1.0+, Kotlin 2.3.0+, KSP 2.3.6+, Room 2.8.0+, `compileSdk = 36`, `minSdk = 26`.

## Guidelines
- Do **not** introduce React Native, Expo, or JavaScript/TypeScript mobile code unless explicitly requested by the user.
- Prefer `collectAsStateWithLifecycle()` in Compose UI and atomic `MutableStateFlow.update { }` in ViewModels.
- Handle edge-to-edge properly (`SystemBarStyle.dark`, `navigationBarsPadding()`, `imePadding()`).
- Always persist workout data locally in Room **before** attempting Health Connect sync, and handle Health Connect exceptions without swallowing `CancellationException`.
- Use the reference datasets/samples in `references/`:
  - `references/exercicios-bd-ptbr/` — Portuguese exercise catalog (873 exercises, CC0).
  - `references/android-health-samples/` — Official Android Health Connect & Wear OS Health Services samples.
