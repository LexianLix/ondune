plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val releaseKeystore = providers.environmentVariable("ONDUNE_KEYSTORE_FILE").orNull
val releaseVersionName = providers.environmentVariable("ONDUNE_VERSION_NAME").orElse("1.1.0")
val releaseVersionCode = providers.environmentVariable("ONDUNE_VERSION_CODE").orElse("18")

android {
    namespace = "app.ondune.music"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.ondune.music"
        minSdk = 31
        targetSdk = 35
        versionCode = releaseVersionCode.get().toInt()
        versionName = releaseVersionName.get()
        testInstrumentationRunner = "app.ondune.music.OnduneTestRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    signingConfigs {
        create("onduneRelease") {
            if (releaseKeystore == null) {
                storeFile = rootProject.file("gradle/signing/fallback.jks")
                storePassword = "ondune-fallback"
                keyAlias = "ondune-fallback"
                keyPassword = "ondune-fallback"
            } else {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("ONDUNE_STORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("ONDUNE_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("ONDUNE_KEY_PASSWORD").get()
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                abiFilters += listOf("arm64-v8a")
            }
            signingConfig = signingConfigs.getByName("onduneRelease")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:player"))
    implementation(libs.hilt)
    ksp(libs.hilt.compiler)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.animation)
    implementation(libs.compose.foundation)
    implementation(libs.compose.graphics)
    implementation(libs.compose.icons)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.haze.core)
    implementation(libs.haze.materials)
    implementation(libs.palette)
    implementation(libs.profileinstaller)
    implementation(libs.zxing.core)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.hilt.testing)
    kspAndroidTest(libs.hilt.compiler)
}
