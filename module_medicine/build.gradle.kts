plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.itcast.module.medicine" // 每个模块不一样
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    // 只依赖基础库，不写其他依赖！！！
    implementation(project(":lib_base1"))
    implementation(project(":lib_remind"))

    implementation("com.google.code.gson:gson:2.10.1")
    // 单元测试依赖
    testImplementation("junit:junit:4.13.2")
}