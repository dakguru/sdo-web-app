import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Supabase URL + anon key are shared with the main Karur SDO app (android-app/local.properties).
val sharedProps = Properties().apply {
    val f = rootProject.file("../android-app/local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun secret(name: String): String = (sharedProps.getProperty(name) ?: "").trim()

android {
    namespace = "com.karursdo.pincode"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.karursdo.pincode"
        minSdk = 26
        targetSdk = 36
        // -Pvc=<n> builds a test copy that reports an older version code (to see the update banner).
        versionCode = (findProperty("vc") as String?)?.toInt() ?: 11
        versionName = "1.0.10"
        buildConfigField("String", "SUPABASE_URL", "\"${secret("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${secret("SUPABASE_ANON_KEY")}\"")
    }

    signingConfigs {
        create("internal") {
            storeFile = file("../../android-app/keystore/karursdo-internal.jks")
            storePassword = System.getenv("KARURSDO_STORE_PW") ?: "karursdo-internal"
            keyAlias = "karursdo"
            keyPassword = System.getenv("KARURSDO_KEY_PW") ?: "karursdo-internal"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("internal")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources { noCompress += "json" }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.animation)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
