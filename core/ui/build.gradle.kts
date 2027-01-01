plugins {
    alias(libs.plugins.base.android.library)
    alias(libs.plugins.base.compose)
    alias(libs.plugins.base.hilt)
    alias(libs.plugins.base.screenshots)
}

dependencies {
    api(projects.base.designsystem)
    api(projects.core.monitor)
    api(projects.core.privileged)
    api(libs.androidx.activity.compose)
    implementation(projects.core.navigation)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
