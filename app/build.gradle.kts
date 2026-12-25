plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.jamesashley.expedition"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.jamesashley.expedition"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters.add("arm64-v8a") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
    buildFeatures { compose = true }
    // Two test classes at a time, as many as org.gradle.workers.max allows on this shared PC.
    testOptions { unitTests.all { it.maxParallelForks = 2 } }
    androidResources { noCompress += listOf("glb", "png", "jpg", "ogg", "wav", "bundle") }
}

dependencies {
    testImplementation(libs.junit)
    implementation(project(":kit"))
}

configurations.all {
    resolutionStrategy {
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}
