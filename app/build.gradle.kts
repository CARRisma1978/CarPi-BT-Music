import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val buildDate: String = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK))

android {
    namespace = "io.github.carrisma1978.carpibtmusic"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.carrisma1978.carpibtmusic"
        minSdk = 31
        targetSdk = 34
        // CI builds use 100 + build number so they always install over local builds (versionCode 2).
        versionCode = System.getenv("BUILD_NUMBER")?.toInt()?.plus(100) ?: 2
        versionName = "0.1." + (System.getenv("BUILD_NUMBER") ?: "0")
        buildConfigField("String", "BUILD_DATE", "\"$buildDate\"")
    }

    buildFeatures { buildConfig = true }

    // The same fixed key as CarPi and CarPi Radio, so every build installs over the last.
    signingConfigs {
        create("carpi") {
            storeFile = file("carpi-debug.keystore")
            storePassword = "android"
            keyAlias = "carpi"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("carpi") }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("carpi")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.24")
}
