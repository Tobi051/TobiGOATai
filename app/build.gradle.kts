plugins {
id("com.google.gms.google-services")
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    base.archivesName.set("TobE")
    namespace = "de.du.tobigoatai"
    compileSdk = 37

    defaultConfig {
        applicationId = "de.du.tobigoatai"
        minSdk = 26
        targetSdk = 35
        versionCode = 61
        versionName = "1.60"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:2.2.20")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.2.20")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.2.20")
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:34.6.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.crypto.tink:tink-android:1.24.0")
implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.0")
implementation("io.ktor:ktor-client-content-negotiation:3.6.0")
implementation("io.ktor:ktor-client-okhttp:3.6.0")
implementation("io.ktor:ktor-client-core:3.6.0")
implementation("com.google.code.gson:gson:2.10.1")
implementation("io.coil-kt:coil-compose:2.6.0")
implementation("androidx.media3:media3-ui:1.5.1")
implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui:1.7.6")
    implementation("androidx.compose.material3:material3:1.3.1")
implementation("androidx.compose.material:material-icons-extended:1.7.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("com.google.mediapipe:tasks-genai:0.10.35")
    implementation("com.google.guava:guava:33.3.1-android")

    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-common:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")

    implementation("com.github.MetrolistGroup.innertubex:innertubex:9470423464f7ed4de400810feb8bb3a42f2b7303")
}
