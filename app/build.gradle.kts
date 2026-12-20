// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

import java.util.Properties

plugins {
    alias(libs.plugins.pvot.android.application)
    alias(libs.plugins.pvot.android.compose)
    alias(libs.plugins.dependency.guard)
}

dependencyGuard { configuration("releaseRuntimeClasspath") { tree = true } }

// The baselines record PvotLib from Maven; a source build in PvotLib/ resolves differently.
val pvotLibFromSource = rootProject.file("PvotLib/settings.gradle.kts").exists()

tasks
    .matching { it.name.startsWith("dependencyGuard") || it.name.startsWith("dependencyTreeDiff") }
    .configureEach { enabled = !pvotLibFromSource }

val releaseKeystore = rootProject.file("keystore.properties")

base { archivesName = "PvotKeyboard-v${rootProject.extra["versionName"]}" }

android {
    namespace = "org.prauga.keyboard"
    ndkVersion = "25.1.8937393"

    defaultConfig {
        applicationId = "org.prauga.keyboard"
        versionCode = rootProject.extra["versionCode"] as Int
        versionName = rootProject.extra["versionName"] as String

        testApplicationId = "org.prauga.keyboard.tests"
        vectorDrawables.useSupportLibrary = false
    }

    sourceSets {
        getByName("androidTest") {
            java.setSrcDirs(listOf("src/benchmark/java"))
            kotlin.setSrcDirs(listOf("src/benchmark/java"))
            assets.setSrcDirs(listOf("src/benchmark/assets"))
            res.setSrcDirs(emptyList<String>())
            manifest.srcFile("src/benchmark/AndroidManifest.xml")
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("shared.keystore")
        }
        if (releaseKeystore.exists()) {
            val keystore = Properties().apply { releaseKeystore.inputStream().use { load(it) } }
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            signingConfig =
                signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        buildConfig = true
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/AndroidNdk.mk")
        }
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    androidResources {
        noCompress += "dict"
    }
}

dependencies {
    implementation(libs.jsr305)
    implementation(libs.androidx.viewpager2)
    implementation(libs.material)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.autofill)
    implementation(libs.pvot.design.system)
    implementation(libs.pvot.design.system.views)
    implementation(libs.pvot.core.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.assertk)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

val injectedSigning = providers.gradleProperty("android.injected.signing.store.file").isPresent

tasks
    .matching { it.name == "bundleRelease" }
    .configureEach {
        doFirst {
            check(releaseKeystore.exists() || injectedSigning) {
                "No upload key: sign from Android Studio or add keystore.properties"
            }
        }
    }
