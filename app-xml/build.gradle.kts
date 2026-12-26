plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.dt.linksanitizer.xml"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dt.linksanitizer.xml"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "2.0-xml"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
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
        viewBinding = false
        compose = false
        dataBinding = false
    }
}

dependencies {
    implementation(project(":shared"))
}
