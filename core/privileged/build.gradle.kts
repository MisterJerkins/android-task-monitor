plugins {
    alias(libs.plugins.base.android.library)
    alias(libs.plugins.base.hilt)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
}

android {
    buildFeatures.aidl = true
    defaultConfig.consumerProguardFiles("consumer-rules.pro")
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    api(projects.base.common)
    api(projects.core.metrics)
    implementation(libs.libsu.core)
    implementation(libs.libsu.service)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    testImplementation(libs.robolectric)
    testImplementation(projects.core.testing)
}
