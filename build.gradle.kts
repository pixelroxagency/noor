// Top-level build file for the Noor Android app.
// Open this project in Android Studio (Hedgehog or newer) and let it sync Gradle.
// Do NOT run a Gradle build on this machine — builds are blocked here by a
// system security check. Build the APK from Android Studio instead.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
