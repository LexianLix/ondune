plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}
dependencies { implementation(libs.serialization.json) }
kotlin {
    jvmToolchain(17)
}
