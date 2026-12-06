plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// CI (.github/workflows/build.yml): versionName from the tag with
// -PappVersionName=X. Without it the build behaves as before.
val ciVersionName: String? = findProperty("appVersionName")?.toString()?.takeIf { it.isNotBlank() }

android {
    namespace = "com.stereoanalogrecorder.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.stereoanalogrecorder.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = ciVersionName ?: "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.activity:activity-ktx:1.8.2")
}
