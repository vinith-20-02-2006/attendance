plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  jvmToolchain(17)

  androidLibrary {
    namespace = "com.attendtrack.shared"
    compileSdk = 37
    minSdk = 26

    androidResources {
      enable = true
    }

    withHostTestBuilder {}.configure {
      isIncludeAndroidResources = false
    }
  }

  listOf(
    iosArm64(),
    iosSimulatorArm64()
  ).forEach { iosTarget ->
    iosTarget.binaries.framework {
      baseName = "ComposeApp"
      isStatic = true
    }
  }

  sourceSets {
    commonMain.dependencies {
      implementation(compose.runtime)
      implementation(compose.foundation)
      implementation(compose.material3)
      implementation(compose.ui)
      implementation(compose.components.resources)
      implementation(compose.components.uiToolingPreview)

      implementation(libs.kmp.lifecycle.viewmodel.compose)
      implementation(libs.kmp.lifecycle.runtime.compose)
      implementation(libs.kmp.navigation3.ui)

      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.datetime)
      implementation(libs.kotlinx.serialization.json)

      implementation(libs.androidx.sqlite)
      implementation(libs.androidx.sqlite.bundled)
    }

    commonTest.dependencies {
      implementation(kotlin("test"))
      implementation(libs.kotlinx.coroutines.test)
    }
  }
}

compose.resources {
  packageOfResClass = "com.attendtrack.shared.generated.resources"
}
