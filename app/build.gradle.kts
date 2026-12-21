plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.bekkenes.eab"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.bekkenes.eab"
        minSdk = 26
        targetSdk = 36
        // Versjonen for utgivelser (F-Droid leser disse to linjene).
        versionCode = 4
        versionName = "0.3.0"

        // GitHub Actions setter byggnummeret, slik at hvert testbygg får en høyere versionCode
        // og appen kan se at det finnes en nyere versjon.
        providers.gradleProperty("eab.byggnummer").orNull?.toIntOrNull()?.let { byggnummer ->
            versionCode = byggnummer
            versionName = "$versionName-bygg.$byggnummer"
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // «github»: lastes ned fra GitHub/eabapp.no og kan oppdatere seg selv.
    // «fdroid»: uten oppdatering i appen og uten nettilgang. Det er denne F-Droid bygger.
    flavorDimensions += "kanal"
    productFlavors {
        create("github") { dimension = "kanal" }
        create("fdroid") { dimension = "kanal" }
    }

    // Fast debug-nøkkel i repoet, slik at nye testbygg kan installeres over
    // gamle uten å avinstallere. Den er offentlig og kun for testversjoner.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // F-Droid ber om at Google-signerte avhengighetsdata ikke legges i APK-en.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
    // Lar Android 13+ vise språkvalg for appen i telefonens innstillinger.
    // Språkene hentes fra res/values-*; standardspråket står i res/resources.properties.
    androidResources {
        generateLocaleConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":regelmotor"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)

    // Skjermbilder til nettsiden (kjøres på emulator i GitHub Actions)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.ui.test.manifest)
}
