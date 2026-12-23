import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val generatePilotConfig by tasks.registering {
    val pilotSources = layout.buildDirectory.dir("generated/pilot")
    val url = providers.environmentVariable("SUPABASE_URL").orElse("").map { it.trim().trimEnd('/') }
    val key = providers.environmentVariable("SUPABASE_ANON_KEY").orElse("").map { it.trim() }
    val demo = providers.gradleProperty("skajDemo").orElse("false")
    inputs.property("url", url)
    inputs.property("publishableKey", key)
    inputs.property("demo", demo)
    outputs.dir(pilotSources)
    doLast {
        val offline = demo.get().toBooleanStrict() || (url.get().isEmpty() && key.get().isEmpty())
        val origin = if (offline) "" else url.get()
        val publicKey = if (offline) "" else key.get()
        require(offline || (origin.matches(Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?")) &&
            publicKey.matches(Regex("sb_publishable_[a-zA-Z0-9_-]+")))) {
            "Set SUPABASE_URL and SUPABASE_ANON_KEY to the HTTPS origin and publishable key."
        }
        val file = pilotSources.get().file("PilotConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText("""
            package org.example.project.pilot
            internal const val pilotOrigin = "$origin"
            internal const val pilotKey = "$publicKey"
        """.trimIndent() + "\n")
    }
}

kotlin {
    jvm()
    js {
        browser()
        binaries.executable()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }
    android {
        namespace = "org.example.project.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonMain.get().kotlin.srcDir(generatePilotConfig)
        androidMain.get().kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
        jvmMain.get().kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
        androidMain.dependencies {
            implementation(libs.androidx.core)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
        }
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        webMain.dependencies {
            implementation(libs.wrappers.browser)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}
