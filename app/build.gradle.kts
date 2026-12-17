import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Release signing credentials live in keystore.properties, which is gitignored.
// Without that file the release build is left unsigned so the project still builds for contributors.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "dev.ahnafnafee.pinnedcalendar"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.ahnafnafee.pinnedcalendar"
        minSdk = 26
        targetSdk = 36
        // Release builds receive these from the Release workflow via -PversionName /
        // -PversionCode (the code is derived from the semver version). Local builds use
        // the defaults below.
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 40101
        versionName = (project.findProperty("versionName") as String?) ?: "4.1.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Distinct id + label (src/debug/res) so a debug build installs alongside the release app.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures { compose = true }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.materialkolor)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.wavy.slider)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.biweekly)
    // Billing logs its own usage to Google through datatransport, which also adds INTERNET.
    // The app promises no network access and no tracking, so the transport is left out;
    // billing wraps every telemetry call in a catch-all and works without it.
    implementation(libs.billing.ktx) {
        exclude(group = "com.google.android.datatransport")
    }
    // Billing brings an old Fragment through Play services; ActivityResult needs 1.3.0 or later.
    implementation(libs.androidx.fragment)
    implementation(libs.play.review.ktx)
    implementation(libs.play.update)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
}
