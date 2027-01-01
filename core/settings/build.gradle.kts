plugins {
    alias(libs.plugins.base.android.library)
    alias(libs.plugins.base.hilt)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(projects.base.settings)
    testImplementation(libs.robolectric)
}
