import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// google-services.json is git-ignored (it holds the Firebase API key). When it
// is present the Firebase plugin is applied and Analytics reports; without it
// the app still builds and runs, just without Analytics.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

// AdMob IDs. Debug builds always use Google's test IDs. For a release build,
// put your real IDs in ~/.gradle/gradle.properties (never in this repo):
//   certmaster.admobAppId=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
//   certmaster.admobInterstitialId=ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
val releaseAdmobAppId = providers.gradleProperty("certmaster.admobAppId").orElse(testAdmobAppId).get()
val releaseInterstitialId = providers.gradleProperty("certmaster.admobInterstitialId").orElse(testInterstitialId).get()

// Release signing: put keystore.properties (git-ignored) next to this file with
//   storeFile=C:/path/to/your.jks
//   storePassword=...
//   keyAlias=...
//   keyPassword=...
// Without it, sign from Android Studio (Build > Generate Signed App Bundle) as before.
val keystoreProps = file("keystore.properties").takeIf { it.exists() }?.let { f ->
    Properties().apply { f.inputStream().use { load(it) } }
}
// For trying a minified release build on an emulator: ./gradlew assembleRelease -Pcertmaster.debugSignRelease=true
val debugSignRelease = providers.gradleProperty("certmaster.debugSignRelease").orNull == "true"

android {
    namespace = "com.MatthewBaerg.certmaster"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.MatthewBaerg.certmaster"
        minSdk = 24
        targetSdk = 36
        versionCode = 5
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystoreProps != null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testAdmobAppId
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$testInterstitialId\"")
            buildConfigField("boolean", "USING_TEST_ADS", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = when {
                debugSignRelease -> signingConfigs.getByName("debug")
                keystoreProps != null -> signingConfigs.getByName("release")
                else -> null
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            manifestPlaceholders["admobAppId"] = releaseAdmobAppId
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$releaseInterstitialId\"")
            buildConfigField("boolean", "USING_TEST_ADS", (releaseInterstitialId == testInterstitialId).toString())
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.billing.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.orgjson.tests)

    debugImplementation(libs.androidx.ui.tooling)
}
