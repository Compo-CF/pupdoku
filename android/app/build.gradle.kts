plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.compofelice.pupdoku"
    compileSdk = 36

    // Signing secrets from local.properties (gitignored) with an env-var fallback for CI.
    val localProps: Map<String, String> = rootProject.file("local.properties")
        .takeIf { it.exists() }
        ?.readLines()
        ?.mapNotNull { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#") || !t.contains("=")) null
            else t.substringBefore("=").trim() to t.substringAfter("=").trim()
        }
        ?.toMap()
        ?: emptyMap()
    fun secret(key: String): String? = localProps[key] ?: System.getenv(key)

    defaultConfig {
        applicationId = "com.compofelice.pupdoku"
        minSdk = 26
        targetSdk = 36
        // CI passes VERSION_CODE (100 + run number) so every build is unique and higher than the last.
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = "1.0.0"

        fun prop(name: String) = (project.findProperty("pupdoku.$name") as String?)?.trim().orEmpty()
        val testApp = "ca-app-pub-3940256099942544~3347511713"
        manifestPlaceholders["admobAppId"] = prop("admobAppId").ifEmpty { testApp }
        buildConfigField("String", "ADMOB_BANNER", "\"${prop("admobBanner")}\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL", "\"${prop("admobInterstitial")}\"")
        buildConfigField("String", "ADMOB_REWARDED", "\"${prop("admobRewarded")}\"")
    }

    signingConfigs {
        // Shared, committed debug keystore (throwaway key) so every machine signs debug builds the same way.
        getByName("debug") {
            storeFile = file("$rootDir/keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Upload key: never committed. Only wired up when the keystore and password are present.
        create("release") {
            val ksFile = rootProject.file(secret("RELEASE_STORE_FILE") ?: "keystore/release.keystore")
            val ksPass = secret("RELEASE_STORE_PASSWORD")
            if (ksFile.exists() && ksPass != null) {
                storeFile = ksFile
                storePassword = ksPass
                keyAlias = secret("RELEASE_KEY_ALIAS") ?: "upload"
                keyPassword = secret("RELEASE_KEY_PASSWORD") ?: ksPass
            }
        }
    }

    buildTypes {
        release {
            val relSigning = signingConfigs.getByName("release")
            if (relSigning.storeFile != null) signingConfig = relSigning
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.billing.ktx)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.play.review)
    // Play services and review-ktx pull androidx.fragment 1.1.0, which Play flags as outdated; pin a current one.
    implementation(libs.androidx.fragment)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
