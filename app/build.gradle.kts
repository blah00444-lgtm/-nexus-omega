plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.nexusomega.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.nexusomega.v2"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0-v2.1"
        // Set to your deployed HTTPS backend URL. No provider key or password belongs in the APK.
        buildConfigField("String", "BACKEND_BASE_URL", "\"https://nexus-omega-api-kt8q.onrender.com\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    testImplementation("junit:junit:4.13.2")
}
