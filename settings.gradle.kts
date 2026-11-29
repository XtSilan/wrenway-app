@file:Suppress("UnstableApiUsage")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "WrenwayApp"

include(":app")
include(":core:model")
include(":core:network")
include(":core:auth")
include(":core:data")
include(":core:designsystem")
include(":core:proxy")
include(":feature:auth")
include(":feature:devices")
