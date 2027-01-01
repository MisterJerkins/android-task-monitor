import java.util.Properties

plugins {
    alias(libs.plugins.base.android.application)
    alias(libs.plugins.base.compose)
    alias(libs.plugins.base.hilt)
}

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf(File::exists)?.inputStream()?.use(::load)
}

android {
    namespace = "app.taskmonitor"
    defaultConfig {
        applicationId = "app.taskmonitor"
        versionCode = 1
        versionName = "0.1.0"
    }
    androidResources.localeFilters += listOf("en", "ru")
    lint {
        checkDependencies = true
        lintConfig = file("lint.xml")
    }
    // The language is chosen in the app, so both have to be installed.
    bundle.language.enableSplit = false
    packaging.resources.excludes += "META-INF/{LICENSE,LICENSE.md,LICENSE.txt,NOTICE,NOTICE.md,NOTICE.txt,DEPENDENCIES}"
    // The key lies outside of the project, `signing.*` in local.properties leads to it. Without one a release gets the debug key.
    val ownKey = localProperties.getProperty("signing.file")?.let { path ->
        signingConfigs.create("own") {
            storeFile = file(path)
            storePassword = localProperties.getProperty("signing.password")
            keyAlias = localProperties.getProperty("signing.alias")
            keyPassword = localProperties.getProperty("signing.keyPassword") ?: storePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = ownKey ?: signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(projects.base.designsystem)
    implementation(projects.base.navigation)
    implementation(projects.core.navigation)
    implementation(projects.core.ui)
    implementation(projects.feature.history)
    implementation(projects.feature.performance)
    implementation(projects.feature.processes)
    implementation(projects.feature.settings)
    implementation(projects.feature.startup)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.ui)
}

// Own tools for trying the app on a device. They are not a part of the project.
file("src/debug/tools.gradle").takeIf(File::exists)?.let { apply(from = it) }
