plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}
android {
    namespace = "scalpatlas.clean.android"
    compileSdk = 35
    defaultConfig {
        applicationId = "scalpatlas.clean.android"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-clean-internal"
    }
    sourceSets.getByName("main").java.srcDir("src/generated/kotlin")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
