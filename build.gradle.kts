// AGP (build and lint classpaths) and Robolectric (tests) bring Bouncy Castle releases with critical
// advisories; every classpath resolves the patched release instead.
buildscript {
    val bouncyCastle = providers.gradleProperty("bouncyCastleVersion").get()
    configurations.configureEach {
        resolutionStrategy.eachDependency { if (requested.group == "org.bouncycastle") useVersion(bouncyCastle) }
    }
}
subprojects {
    val bouncyCastle = providers.gradleProperty("bouncyCastleVersion").get()
    configurations.configureEach {
        resolutionStrategy.eachDependency { if (requested.group == "org.bouncycastle") useVersion(bouncyCastle) }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}
