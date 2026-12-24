plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing comes from environment variables (GitHub Actions secrets),
// never from files in Git. Without them, only the debug APK is built.
val releaseKeystore = System.getenv("TALEEM_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "store.taleemerp.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "store.taleemerp.app"
        minSdk = 23
        targetSdk = 36
        // Each release build gets a higher number (CI run number), so a new APK always installs over the old one.
        versionCode = (System.getenv("TALEEM_VERSION_CODE") ?: "1").toInt()
        versionName = "1.0.$versionCode"
        buildConfigField("String", "API_BASE_URL", "\"${(project.findProperty("taleemApiUrl") as String?) ?: "https://taleemerp.net/"}\"")
        vectorDrawables.useSupportLibrary = true
        // Firebase (instant notifications). These identify the app to Firebase; they are not secrets,
        // but they live in GitHub secrets / gradle properties so each build can point at its own project.
        // Left empty, the app works normally without phone pushes and says so in Profile.
        fun prop(name: String) = (project.findProperty(name) as String?) ?: System.getenv(name) ?: ""
        listOf("FIREBASE_API_KEY", "FIREBASE_APP_ID", "FIREBASE_PROJECT_ID", "FIREBASE_SENDER_ID").forEach { key ->
            buildConfigField("String", key, "\"${prop(key).replace("\"", "")}\"")
        }
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("TALEEM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TALEEM_KEY_ALIAS")
                keyPassword = System.getenv("TALEEM_KEY_PASSWORD")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        // Only for :baselineprofile. Like the release, but pointed at a made-up school on the phone
        // itself. The Baseline Profile needs the real names, so it is shrunk only with -Pshrunk: then
        // it is the app people get, for measuring and for trying it on other phones.
        create("benchmark") {
            initWith(getByName("release"))
            val shrunk = providers.gradleProperty("shrunk").isPresent
            isMinifyEnabled = shrunk
            isShrinkResources = shrunk
            isProfileable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            buildConfigField("String", "API_BASE_URL", "\"http://127.0.0.1:8099/\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        // Screenshot tests (Roborazzi) write PNGs to app/screenshots/.
        unitTests.all {
            it.systemProperty("roborazzi.test.record", "true")
            // Say in the build log what went wrong, not only which test failed.
            it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.compose.material3.window.size)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime)
    // Installs the Baseline Profile (src/main/baseline-prof.txt) on phones that get the app from our website.
    implementation(libs.androidx.profileinstaller)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
