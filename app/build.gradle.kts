plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.ksp)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "com.daniakash.plaintube"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.daniakash.plaintube"
    minSdk = 26
    targetSdk = 36
    versionCode = 2
    versionName = "0.1.1"
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
  }

  // Google Play's encrypted list of dependencies. Nobody else can read it, and it has no use outside Play.
  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }

  buildFeatures { compose = true }

  testOptions { unitTests.isIncludeAndroidResources = true }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }

  lint {
    warningsAsErrors = true
    abortOnError = true
    checkAllWarnings = true
    checkDependencies = true
    checkReleaseBuilds = true
    lintConfig = rootProject.file("config/lint/lint.xml")
  }
}

ksp {
  arg("room.schemaLocation", layout.projectDirectory.dir("schemas").asFile.path)
  // Room's generated Kotlin trips the strict compiler warnings; its Java output builds clean.
  arg("room.generateKotlin", "false")
}

kotlin {
  jvmToolchain(21)
  compilerOptions {
    allWarningsAsErrors.set(true)
    extraWarnings.set(true)
  }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.compose.bom))
  implementation(libs.compose.ui)
  implementation(libs.compose.foundation)
  implementation(libs.compose.material3)
  implementation(libs.compose.ui.tooling.preview)
  implementation(libs.material.color.utilities)
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)
  implementation(libs.datastore.preferences)
  implementation(libs.navigation3.runtime)
  implementation(libs.navigation3.ui)
  implementation(libs.lifecycle.runtime.compose)
  implementation(libs.lifecycle.process)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.webkit)
  implementation(libs.jsoup)
  implementation(libs.okhttp)
  implementation(libs.coil.compose)
  implementation(libs.coil.network.okhttp)
  debugImplementation(libs.compose.ui.tooling)

  debugImplementation(libs.compose.ui.test.manifest)

  testImplementation(libs.junit4)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.test.ext.junit)
  testImplementation(platform(libs.compose.bom))
  testImplementation(libs.compose.ui.test.junit4)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.turbine)
  testImplementation(libs.mockwebserver3)
}
