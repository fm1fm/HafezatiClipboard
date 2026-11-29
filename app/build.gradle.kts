
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.hafezati.clipboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hafezati.clipboard"
        minSdk = 23
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"
    }
}
