pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") } // 🔥 加这一行
    }
}

rootProject.name = "healthy"
include(":app")
include(":lib_base1")
include(":lib_data")
include(":lib_remind")
include(":module_medicine")
include(":module_health")
include(":module_user")
