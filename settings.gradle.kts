pluginManagement {
    includeBuild("base/build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") { content { includeGroupAndSubgroups("com.github") } }
    }
    versionCatalogs {
        create("libs") { from(files("base/gradle/libs.versions.toml")) }
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "TaskMonitor"

include(
    ":app",
    ":base:common",
    ":base:designsystem",
    ":base:navigation",
    ":base:settings",
    ":base:test-versions",
    ":base:testing",
    ":core:metrics",
    ":core:monitor",
    ":core:navigation",
    ":core:privileged",
    ":core:settings",
    ":core:testing",
    ":core:ui",
    ":feature:history",
    ":feature:performance",
    ":feature:processes",
    ":feature:settings",
    ":feature:startup",
)
