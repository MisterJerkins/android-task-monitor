plugins {
    alias(libs.plugins.base.android.feature)
}

dependencies {
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.ui)
    testImplementation(projects.core.testing)
}
