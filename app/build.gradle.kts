plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    buildFeatures {
        viewBinding = true
    }

    namespace = "com.itcast.healthy"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.itcast.healthy"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
}

dependencies {
    implementation(project(":module_medicine"))
    implementation(project(":module_health"))
    implementation(project(":module_user"))
    implementation(project(":lib_base1"))
    implementation(project(":lib_data"))
    implementation(project(":lib_remind"))
    implementation ("androidx.recyclerview:recyclerview:1.3.2")
    implementation ("com.squareup.okhttp3:okhttp:4.10.0")
}