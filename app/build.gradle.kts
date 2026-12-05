import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.dagger.hilt.android")
}

// Local configuration (never committed): read from local.properties, then from environment variables.
// See local.properties.example at the repository root.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun config(name: String, default: String = ""): String =
    localProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: default

// Base URL of the SafeSpotAPI backend. Default: the API running locally, seen from the Android emulator.
val apiBaseUrl = config("SAFESPOT_API_URL", "http://10.0.2.2:5266/").let { if (it.endsWith("/")) it else "$it/" }

android {
    namespace = "ch.y.bitite.safespot"
    compileSdk = 35

    defaultConfig {
        applicationId = "ch.y.bitite.safespot"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "BASE_URL_IMAGES", "\"${apiBaseUrl}uploads/\"")
        // Google Maps key injected into AndroidManifest.xml (${MAPS_API_KEY}), never hard-coded.
        manifestPlaceholders["MAPS_API_KEY"] = config("MAPS_API_KEY")
        buildConfigField("boolean", "MAPS_KEY_CONFIGURED", config("MAPS_API_KEY").isNotBlank().toString())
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    testOptions {
        // Lets plain JVM unit tests call android.util.Log without crashing.
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources {
            excludes += "META-INF/gradle/incremental.annotation.processors"
        }
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.lifecycle.livedata.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    implementation(libs.retrofit)
    implementation(libs.converter.gson)
    implementation(libs.play.services.location)
    implementation(libs.play.services.maps)
    implementation(libs.android.maps.utils)
    implementation(libs.glide)
    implementation(libs.logging.interceptor)
    implementation(libs.hilt.android)
    annotationProcessor(libs.hilt.compiler) // annotationProcessor (Java project, no kapt)
    implementation(libs.rxjava)
    implementation(libs.rxandroid)
    implementation(libs.annotation)
    // To use the Java-compatible @androidx.annotation.OptIn API annotation
    implementation(libs.annotation.experimental)

    // Room (local cache of validated reports)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.core.testing)
    testImplementation(libs.mockwebserver)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
