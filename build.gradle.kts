// AGP brings Bouncy Castle 1.79, which has critical advisories; the build classpath uses a patched release.
buildscript {
    dependencies {
        constraints {
            listOf("bcprov", "bcpkix", "bcutil").forEach { classpath("org.bouncycastle:$it-jdk18on:1.87") }
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}
