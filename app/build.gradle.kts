plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    buildFeatures { viewBinding = true }
    namespace = "com.itcast.healthy"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.itcast.healthy"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true // 🔥 必须加
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // 🔥 核心 AndroidX 必须写在这里！不能只依赖模块
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    // 模块
    implementation(project(":lib_base1"))
    implementation(project(":lib_remind"))
    implementation(project(":module_medicine"))
    implementation(project(":module_health"))
    implementation(project(":module_user"))
    implementation(project(":lib_data"))

    // 其他
    implementation("com.squareup.okhttp3:okhttp:4.10.0")
    implementation(files("libs/Msc.jar"))
}