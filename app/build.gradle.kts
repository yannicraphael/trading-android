import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// GitHub Actions übergibt die Nummer mit -PversionCode=…; ohne Angabe gilt 1.
val appVersionCode = providers.gradleProperty("versionCode").map(String::toInt).getOrElse(1)

// Nur gesetzt, wenn signiert werden soll. Der Keystore liegt nie im Repo.
val keystorePath = providers.environmentVariable("KEYSTORE_FILE").orNull

android {
    namespace = "ch.privat.chartcraft"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "ch.privat.chartcraft"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = "0.1.$appVersionCode"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Entfernt ungenutzten Code und macht den Rest schneller, siehe proguard-rules.pro.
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
        buildConfig = true
        compose = true
    }

    // Die volle Fehlermeldung steht so direkt im Protokoll von GitHub Actions.
    testOptions {
        unitTests.all {
            it.testLogging { exceptionFormat = TestExceptionFormat.FULL }
        }
    }
}

// Die Schema-Dateien gehören ins Repo. Sie sind die Grundlage für spätere Migrationstests.
room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.sqlite.bundled)
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.androidx.room.compiler)

    // Dieselbe Datenbank-Bibliothek für den Computer, auf dem die Tests laufen.
    testImplementation(libs.androidx.sqlite.bundled.jvm)
    testImplementation(libs.junit)
}
