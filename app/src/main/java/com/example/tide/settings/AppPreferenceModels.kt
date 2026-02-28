package com.example.tide.settings

enum class FocusProfile {
    ALL,
    WORK,
    PERSONAL,
    NIGHT
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class CategoryColorStyle {
    EXPRESSIVE,
    SOFT
}

enum class CategoryColorToken {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    ERROR,
    SURFACE
}

enum class AppLanguage(val languageTag: String) {
    ENGLISH("en"),
    SPANISH("es")
}
