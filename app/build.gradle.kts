plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from the environment, so no key ever sits in the repository.
val keystorePath = providers.environmentVariable("LUXAERIS_KEYSTORE").orNull?.takeIf(String::isNotBlank)

android {
    namespace = "io.github.jeroenzzx.luxaeris"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.jeroenzzx.luxaeris"
        minSdk = 34
        targetSdk = 36
        versionCode = 11
        versionName = "0.8.1"
        // The part that runs the model comes for four kinds of chips. Phones with Android 14 have this one.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("LUXAERIS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("LUXAERIS_KEY_ALIAS")
                keyPassword = System.getenv("LUXAERIS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            // Theme Park and launchers find the icons by name, so none of them may be left out as unused.
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // As fast as a release, but installs over the debug app: for trying a version on a phone.
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-test"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    lint {
        // Mistakes that open a door. Lint only warns about most of these by itself.
        error += listOf(
            "AddJavascriptInterface", "AllowAllHostnameVerifier", "BadHostnameVerifier", "CustomX509TrustManager",
            "ExportedContentProvider", "ExportedReceiver", "ExportedService", "HardcodedDebugMode",
            "InsecureBaseConfiguration", "IntentFilterExportedReceiver", "PackagedPrivateKey", "SetJavaScriptEnabled",
            "TrustAllX509TrustManager", "UnprotectedSMSBroadcastReceiver", "UnsafeDynamicallyLoadedCode",
            "UnspecifiedImmutableFlag", "UnspecifiedRegisterReceiverFlag", "WorldReadableFiles", "WorldWriteableFiles",
        )
    }

    androidResources {
        localeFilters += listOf("en", "nl")
        noCompress += "tflite"
    }
}

// Every library in the app, with its version, is written down in gradle.lockfile. One that is new or changed, also when
// another library brings it along, stops the build until that file is updated:
// ./gradlew :app:dependencies --configuration releaseRuntimeClasspath --write-locks
dependencyLocking { lockMode = LockMode.STRICT }
configurations.matching { it.name == "releaseRuntimeClasspath" }.configureEach {
    resolutionStrategy.activateDependencyLocking()
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("dev.chrisbanes.haze:haze:2.3.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.3.0")
    implementation("com.google.ai.edge.litert:litert:2.5.0") {
        // Only for a part of LiteRT that this app does not use.
        exclude("com.google.guava", "guava")
        exclude("org.jetbrains.kotlinx", "kotlinx-coroutines-guava")
    }

    testImplementation("junit:junit:4.13.2")
}
