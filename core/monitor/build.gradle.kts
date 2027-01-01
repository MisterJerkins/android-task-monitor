plugins {
    alias(libs.plugins.base.android.library)
    alias(libs.plugins.base.compose)
    alias(libs.plugins.base.hilt)
}

android {
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    api(projects.core.metrics)
    api(projects.core.privileged)
    api(projects.core.settings)
    implementation(libs.androidx.core)
    testImplementation(libs.robolectric)
}
