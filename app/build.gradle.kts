plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The key for public downloads lives outside this folder. Without it, the release build is simply unsigned.
val releaseKeys = File(System.getenv("PHONE_PET_KEYS") ?: "${System.getProperty("user.home")}/.phone-pet-signing")

android {
    namespace = "dev.phonepet"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.phonepet"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (File(releaseKeys, "phone-pet-release.jks").exists()) {
            create("release") {
                val password = File(releaseKeys, "password.txt").readText().trim()
                storeFile = File(releaseKeys, "phone-pet-release.jks")
                storePassword = password
                keyAlias = "phonepet"
                keyPassword = password
            }
        }
    }

    // Leaves out a block that only Google can read.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // The release build, signed with the debug key, for trying real speed on your own phone.
        create("fast") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        checkDependencies = true
    }
}

dependencies {
    implementation(project(":health"))
    implementation(project(":bunny"))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    testImplementation(libs.junit)
}
