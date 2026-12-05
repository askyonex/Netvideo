import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// TMDB-Key: aus Umgebungsvariable (GitHub Secret) oder local.properties
val tmdbKey: String = System.getenv("TMDB_API_KEY")?.trim().orEmpty().ifEmpty {
    val f = rootProject.file("local.properties")
    if (f.exists()) {
        val p = Properties()
        f.inputStream().use { p.load(it) }
        p.getProperty("TMDB_API_KEY", "").trim()
    } else ""
}

android {
    namespace = "de.netvideo.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "de.netvideo.app"
        minSdk = 25
        targetSdk = 34
        versionCode = 1
        versionName = "0.1"
        buildConfigField("String", "TMDB_KEY", "\"$tmdbKey\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
