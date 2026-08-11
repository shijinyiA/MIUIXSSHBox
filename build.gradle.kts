plugins {
    id("com.android.application") version "8.7.3" apply false
    // MIUIX 0.9.3 ships Kotlin metadata 2.4.0 — compiler must be >= 2.4.0
    id("org.jetbrains.kotlin.android") version "2.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.0" apply false
}
