plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "vn.qltc.sokysu"
    compileSdk = 35

    defaultConfig {
        applicationId = "vn.qltc.sokysu"
        minSdk = 26
        targetSdk = 35
        versionCode = 17
        versionName = "1.7.6"
    }
    buildTypes {
        // Installs next to the real app, so trying something out never touches the real ledger.
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Widget tests inflate the real layouts; use Google's Maven Central mirror
    // so Robolectric does not hit repo1.maven.org HTTP 429 rate limits on CI.
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Isolate Robolectric/Compose classes so static frame-clock or UI state cannot leak between suites.
            it.forkEvery = 1
            it.systemProperty(
                "robolectric.dependency.repo.url",
                System.getProperty("robolectric.dependency.repo.url")
                    ?: "https://maven-central.storage-download.googleapis.com/maven2",
            )
        }
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
