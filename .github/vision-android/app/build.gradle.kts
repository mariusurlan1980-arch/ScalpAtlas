plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}
android {
    namespace = "com.scalpatlas.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.scalpatlas.livealerts"
        minSdk = 26
        targetSdk = 34
        versionCode = 677
        versionName = "677-SA-independent-clock-start"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("com.google.mlkit:text-recognition:16.0.1") }
