plugins {
    alias(libs.plugins.base.android.library)
}

dependencies {
    api(projects.base.testing)
    api(projects.core.monitor)
}
