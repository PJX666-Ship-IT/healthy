plugins {
    alias(libs.plugins.android.library) // 改成 library
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.itcast.module_user"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        targetSdk = 36

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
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
    // 只依赖基础库（不重复依赖 appcompat/material）
    implementation(project(":lib_base1"))
    // 单元测试依赖
    testImplementation("junit:junit:4.13.2")
}