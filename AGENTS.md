# Repository Guidelines

## Project Structure & Module Organization
This repository is a single-module Android app built with Gradle Kotlin DSL.

- `app/`: Main Android application module.
- `app/src/main/java/com/example/tide/`: Kotlin source (entry point: `MainActivity.kt`).
- `app/src/main/res/`: Android resources (`values/`, `drawable/`, `mipmap/`, `xml/`).
- `app/src/test/`: Local JVM unit tests.
- `app/src/androidTest/`: Instrumented device/emulator tests.
- `gradle/libs.versions.toml`: Central dependency and plugin versions.

Prefer organizing new code by feature package under `com.example.tide` rather than placing everything in a single file.

## Build, Test, and Development Commands
Run from repository root (`./gradlew` on Linux/macOS, `gradlew.bat` on Windows):

- `./gradlew assembleDebug`: Build the debug APK.
- `./gradlew test`: Run local unit tests in `app/src/test`.
- `./gradlew connectedAndroidTest`: Run instrumented tests on a connected device/emulator.
- `./gradlew lint`: Run Android lint checks.
- `./gradlew clean`: Clean build outputs.

## Coding Style & Naming Conventions
- Follow Kotlin style with 4-space indentation and no tabs.
- Use `PascalCase` for classes/composables, `camelCase` for functions/variables, and `UPPER_SNAKE_CASE` for constants.
- Keep composables small and reusable; move theme-related updates to `app/src/main/java/com/example/tide/ui/theme/`.
- Manage library/plugin versions through `gradle/libs.versions.toml` instead of hardcoding versions in module files.

## Testing Guidelines
- Frameworks: JUnit4 (unit tests), AndroidX test runner + Espresso (instrumented tests).
- Name tests descriptively (examples: `addition_isCorrect`, `whenInputIsInvalid_thenShowsError`).
- Add/adjust tests for any behavior changes in ViewModels, persistence (Room/DataStore), navigation, or UI state.
- Run `./gradlew test lint` before opening a PR; include `connectedAndroidTest` for device-dependent changes.

## Commit & Pull Request Guidelines
Current history is minimal (initial `first commit`), so use a clear convention going forward:

- Commit format: short imperative subject, optionally Conventional Commits (e.g., `feat: add tide entry screen`).
- Keep commits focused and logically grouped.
- PRs should include: what changed, why, how it was tested (commands/device), and screenshots for UI updates.
- Link related issues/tasks and call out follow-up work explicitly.

## Security & Configuration Tips
- Never commit secrets, signing configs, or machine-specific files (`local.properties` is ignored).
- Review dependency updates in `gradle/libs.versions.toml` for compatibility with Kotlin/AGP versions.

## MCPs and Tools (Docs & Examples)

### Rules
- **Never guess APIs or versions.** If you are not 100% sure about a Kotlin/AndroidX/Compose API, use `context7` first to retrieve the **exact signature** and **minimal usage notes**.

- **Google stack (Android / Firebase / Google Cloud):** prefer `google_dev_knowledge` when available.
  - Use it to search/retrieve canonical docs for `developer.android.com`, `firebase.google.com`, `cloud.google.com`, etc.
  - Avoid scraping Google domains via `WebFetch` when possible (it may fail due to anti-bot/redirects).

- Use the MCP tool `grep` to pull **real-world usage/examples** from GitHub:
  - **After** you have verified the API with `context7` or `google_dev_knowledge`, or
  - When you need **idiomatic patterns** and practical implementations.
  - Do **not** use shell-based GitHub searching (e.g., `gh` CLI) for examples—use the MCP tool `grep` instead.

- **Keep context small.** Retrieve only what you need (usually **1–2 relevant snippets**) and then implement.
