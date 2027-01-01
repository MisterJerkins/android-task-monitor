plugins {
    alias(libs.plugins.base.android.library)
    alias(libs.plugins.kotlin.parcelize)
}

dependencies {
    testImplementation(libs.robolectric)
}
