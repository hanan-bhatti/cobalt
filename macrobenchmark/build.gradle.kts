plugins {
  id("com.android.test")
}

android {
  namespace = "com.hanan_bhatti.cobalt.macrobenchmark"
  compileSdk = 37
  targetProjectPath = ":app"
  experimentalProperties["android.experimental.self-instrumenting"] = true

  defaultConfig {
    minSdk = 31
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  buildTypes {
    create("benchmark") {
      isDebuggable = true
      signingConfig = signingConfigs.getByName("debug")
    }
  }
}

androidComponents {
  beforeVariants(selector().all()) { variant ->
    variant.enable = variant.buildType == "benchmark"
  }
}

dependencies {
  implementation(libs.androidx.benchmark.macro)
  implementation(libs.androidx.test.uiautomator)
}
