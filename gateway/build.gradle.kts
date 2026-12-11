plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// "TaleemERP SMS Phone": a small separate app for the school's own Android phone.
// It is installed from the website (not Play Store) because Play does not allow
// apps that send SMS in the background. Same signing key as the main app when configured.
val releaseKeystore = System.getenv("TALEEM_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "store.taleemerp.gateway"
    compileSdk = 36

    defaultConfig {
        applicationId = "store.taleemerp.gateway"
        minSdk = 21
        targetSdk = 36
        // Each release build gets a higher number (CI run number), so a new APK always installs over the old one.
        versionCode = (System.getenv("TALEEM_VERSION_CODE") ?: "1").toInt()
        versionName = "1.0.$versionCode"
        buildConfigField("String", "API_BASE_URL", "\"${(project.findProperty("taleemApiUrl") as String?) ?: "https://taleemerp.store/"}\"")
        vectorDrawables.useSupportLibrary = true
        // A phone camera scanning the website's QR can open this app directly.
        // Firebase: lets the website wake this app with a silent push (battery saver), like WhatsApp.
        // FIREBASE_SMS_APP_ID is this app's own id in the Firebase project (Android app "store.taleemerp.gateway");
        // without it the main app's id is tried. Left empty, the app simply stays awake ("Always on").
        fun prop(name: String) = (project.findProperty(name) as String?) ?: System.getenv(name) ?: ""
        val smsAppId = prop("FIREBASE_SMS_APP_ID").ifBlank { prop("FIREBASE_APP_ID") }
        buildConfigField("String", "FIREBASE_APP_ID", "\"${smsAppId.replace("\"", "")}\"")
        listOf("FIREBASE_API_KEY", "FIREBASE_PROJECT_ID", "FIREBASE_SENDER_ID").forEach { key ->
            buildConfigField("String", key, "\"${prop(key).replace("\"", "")}\"")
        }
        manifestPlaceholders["pairHost"] = ((project.findProperty("taleemApiUrl") as String?) ?: "https://taleemerp.store/").substringAfter("://").substringBefore('/').substringBefore(':')
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("TALEEM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TALEEM_KEY_ALIAS")
                keyPassword = System.getenv("TALEEM_KEY_PASSWORD")
                enableV1Signing = true // Android 5/6 phones
                enableV2Signing = true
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
        unitTests.all { it.systemProperty("roborazzi.test.record", "true") }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // QR scanning through Google Play services: tiny, no camera permission, scanner screen downloaded by the phone on first use.
    implementation(libs.play.services.code.scanner)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
