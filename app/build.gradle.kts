import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing is read from keystore.properties (git-ignored) or environment
// variables, never from committed files. See README "Signed App Bundle".
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? = keystoreProps.getProperty(key) ?: System.getenv(env)

// AdMob: app ID and release ad unit IDs come from gradle.properties (gridaveli.admob.*).
fun admob(key: String): String = (project.findProperty("gridaveli.admob.$key") as String?)?.trim().orEmpty()
// Google's official test ad units — always used by debug builds.
val testBanner = "ca-app-pub-3940256099942544/9214589741"
val testInterstitial = "ca-app-pub-3940256099942544/1033173712"
val testRewarded = "ca-app-pub-3940256099942544/5224354917"

android {
    namespace = "com.gridaveli.wordsearch"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gridaveli.wordsearch"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        manifestPlaceholders["admobAppId"] = admob("appId")
    }

    signingConfigs {
        val storePath = signingValue("storeFile", "GRIDAVELI_KEYSTORE")
        if (storePath != null) {
            create("release") {
                storeFile = file(storePath)
                storePassword = signingValue("storePassword", "GRIDAVELI_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "GRIDAVELI_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "GRIDAVELI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$testBanner\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$testInterstitial\"")
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"$testRewarded\"")
        }
        release {
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${admob("bannerId")}\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${admob("interstitialId")}\"")
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"${admob("rewardedId")}\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.play.games.v2)
    implementation(libs.play.services.ads)
    implementation(libs.ump)

    testImplementation(libs.junit)
}
