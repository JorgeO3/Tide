# Project Overview: Tide

Tide is a modern Android application built with Kotlin and Jetpack Compose. It follows current Android development best practices, utilizing Material 3 for its UI and a variety of Jetpack libraries for architecture and data management.

## Main Technologies

- **Language:** [Kotlin 2.0.21](https://kotlinlang.org/)
- **UI Framework:** [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material 3
- **Database:** [Room](https://developer.android.com/training/data-storage/room) for local persistence
- **Preference Storage:** [DataStore](https://developer.android.com/topic/libraries/architecture/datastore)
- **Background Tasks:** [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager)
- **Navigation:** [Navigation Compose](https://developer.android.com/jetpack/compose/navigation)
- **Build System:** Gradle (Kotlin DSL) with Version Catalogs (`libs.versions.toml`)

## Project Structure

The project follows the standard Android Gradle structure:

- `app/`: Main application module.
  - `src/main/java/com/example/tide/`: Kotlin source code.
    - `MainActivity.kt`: Entry point of the application.
    - `ui/theme/`: Compose Material 3 theme definitions.
  - `src/main/res/`: Android resources (drawables, layouts, values).
  - `src/test/`: Local unit tests.
  - `src/androidTest/`: Instrumented tests for Android devices/emulators.

## Building and Running

Key commands for development (use `./gradlew` on Linux/macOS or `gradlew.bat` on Windows):

- **Build Debug APK:** `./gradlew assembleDebug`
- **Run Unit Tests:** `./gradlew test`
- **Run Instrumented Tests:** `./gradlew connectedAndroidTest`
- **Run Lint:** `./gradlew lint`
- **Clean Project:** `./gradlew clean`

## Development Conventions

- **Compose First:** All new UI components should be built using Jetpack Compose.
- **Dependency Management:** All dependencies are managed in `gradle/libs.versions.toml`.
- **Kotlin Features:** Use Kotlin 2.0 features where appropriate.
- **Architecture:** (Inferred) Likely following MVVM or MVI patterns as recommended by Google, given the inclusion of ViewModels and Compose.
