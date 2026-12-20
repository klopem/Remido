plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied anywhere: AGP 9 has built-in Kotlin. Declaring it here picks the Kotlin
    // version that built-in Kotlin uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
