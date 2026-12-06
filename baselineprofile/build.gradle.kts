plugins {
  id("com.android.test")
  alias(libs.plugins.androidx.baselineprofile)
}

android {
  namespace = "com.hanan_bhatti.cobalt.baselineprofile"
  compileSdk = 37
  targetProjectPath = ":app"

  defaultConfig {
    minSdk = 33
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }
  buildTypes {
    create("benchmark")
  }
}

androidComponents {
  beforeVariants(selector().all()) { variant ->
    variant.enable = variant.buildType == "nonMinifiedBenchmark"
  }
}

baselineProfile {
  useConnectedDevices = true
}

dependencies {
  implementation(libs.androidx.benchmark.macro)
  implementation(libs.androidx.runner)
  implementation(libs.androidx.test.uiautomator)
}
