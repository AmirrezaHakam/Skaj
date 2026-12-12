plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
}

plugins.withType<org.jetbrains.kotlin.gradle.targets.wasm.yarn.WasmYarnPlugin> {
    tasks.configureEach {
        if (name == "kotlinWasmUpgradePackageLock") {
            // The Kotlin plugin exposes the npm lock task even when Wasm uses Yarn.
            dependsOn("kotlinWasmUpgradeYarnLock")
            enabled = false
        }
    }
}
