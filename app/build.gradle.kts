plugins { id("com.android.application") }

android {
    namespace = "com.rioagent.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.rioagent.app"
        minSdk = 35
        targetSdk = 36
        versionCode = 32
        versionName = "2.9.7"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
}

