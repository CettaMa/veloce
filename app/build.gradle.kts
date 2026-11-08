import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.kotlin.kapt)
}

// Local, un-committed secrets/config. local.properties already exists for
// sdk.dir; CARTO_API_KEY is optional there and falls back to the public
// default key baked in below, so a fresh checkout builds with zero setup.
val localProperties = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) load(f.inputStream())
}
val cartoApiKey: String = localProperties.getProperty("CARTO_API_KEY")
    ?: "cb1_2ew3_1_dbbdad4a42a2c9c38df8da88"

// Optional release signing. Absent on a fresh checkout / CI without secrets;
// release then builds unsigned rather than failing the build.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) load(keystorePropertiesFile.inputStream())
}

android {
    namespace = "com.example.gpsspeedlogger"
    compileSdk = 36
    defaultConfig {
        // Real reverse-domain id (the com.example.* template id is not
        // publishable). The Kotlin package/namespace above is unaffected.
        applicationId = "com.speedlab.gpslogger"
        minSdk = 29
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"

        ndk{
            abiFilters.addAll(listOf("arm64-v8a","armeabi-v7a"))
        }

        buildConfigField("String", "CARTO_API_KEY", "\"$cartoApiKey\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = true
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }
}

kotlin {
}

kapt {
    arguments {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
}

android {
    sourceSets {
        // Room migration tests read exported schemas from app assets.
        // Debug-variant only: schemas never ship in release builds.
        getByName("debug").assets.srcDirs("$projectDir/schemas")
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// Room schema JSONs are exposed to unit tests via the test assets srcDir
// above (AGP 9 merges them into unit-test resources when
// includeAndroidResources is enabled).

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Room
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  kapt(libs.room.compiler)
  testImplementation(libs.room.testing)
  androidTestImplementation(libs.room.testing)

  // Settings (DataStore) + serialization
  implementation(libs.datastore.preferences)
  implementation(libs.kotlinx.serialization.json)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.test.monitor)
  testImplementation(libs.androidx.test.core)

  // Location
  implementation(libs.play.services.location)
  implementation(libs.maplibre)
}
