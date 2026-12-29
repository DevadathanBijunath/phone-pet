pluginManagement {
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
    }
}

rootProject.name = "phone-pet"

// health: the pet's rules. Plain Kotlin with no Android in it, so it can be tested on any computer.
// bunny: how the pet moves. Plain Kotlin too, checked against exact poses.
// app: everything you see on the phone.
include(":health", ":bunny", ":app")
