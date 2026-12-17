plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}
android {
    namespace = "app.ondune.music.core.player"
    compileSdk = 35
    defaultConfig { minSdk = 31 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":core:model"))
    api(libs.coroutines.core)
    implementation(project(":core:data"))
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.hilt)
    implementation(libs.media3.exoplayer)
    api(libs.media3.session)
    implementation(libs.media3.okhttp)
    implementation(libs.okhttp)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
}
