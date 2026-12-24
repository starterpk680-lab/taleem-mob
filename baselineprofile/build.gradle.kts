plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

// Makes the app's Baseline Profile: the list of code Android prepares in advance, so the first
// start and the first scroll are smoother. It runs the app on an emulator against a made-up school
// on the emulator itself (never the live site). Run by .github/workflows/baseline-profile.yml.
android {
    namespace = "store.taleemerp.baselineprofile"
    compileSdk = 36

    defaultConfig {
        // The benchmark library needs Android 9 (see the manifest); PhoneTest does without it on older phones.
        minSdk = 23
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    buildTypes {
        // Same name as the app's build type it runs against.
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release" // :core has no build type of this name
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true // the made-up school's dates, on Android 6 and 7
    }

    testOptions.managedDevices.localDevices {
        create("phone34") {
            device = "Pixel 6"
            apiLevel = 34
            systemImageSource = "aosp"
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.okhttp.mockwebserver)
}
