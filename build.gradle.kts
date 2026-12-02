plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.ktfmt) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.kotlin.serialization) apply false
}

subprojects {
  apply(plugin = "com.ncorti.ktfmt.gradle")
  extensions.configure<com.ncorti.ktfmt.gradle.KtfmtExtension> {
    googleStyle()
    maxWidth.set(120)
  }

  apply(plugin = "dev.detekt")
  extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
    buildUponDefaultConfig.set(true)
    allRules.set(false)
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
  }
}
