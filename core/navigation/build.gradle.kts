plugins {
    alias(libs.plugins.base.android.library)
    alias(libs.plugins.base.compose)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.androidx.navigation3.runtime)
}
