plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("androidx.baselineprofile")
}

// Nomor build GitHub Actions dipakai sebagai versi; build lokal memakai nilai bawaan
val nomorBuild = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()

android {
    namespace = "id.tabungku.app"
    compileSdk = 35

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    defaultConfig {
        applicationId = "id.tabungku.app"
        minSdk = 24
        targetSdk = 35
        versionCode = nomorBuild ?: 6
        versionName = if (nomorBuild != null) "4.1.$nomorBuild" else "4.1"
    }

    // Kunci rilis tetap dari GitHub Secrets; tanpa itu dipakai kunci debug
    val berkasKunci = System.getenv("KUNCI_BERKAS")
    signingConfigs {
        if (!berkasKunci.isNullOrBlank()) {
            create("rilis") {
                storeFile = file(berkasKunci)
                storePassword = System.getenv("KUNCI_SANDI")
                keyAlias = "tabungku"
                keyPassword = System.getenv("KUNCI_SANDI")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("rilis") ?: signingConfigs.getByName("debug")
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    baselineProfile(project(":baselineprofile"))
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
