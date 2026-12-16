import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.INT
import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("com.android.lint")
    id("kotlin-parcelize")
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.aboutlibraries)
    alias(libs.plugins.buildkonfig)
}

val versionNameProvider = requireMetadata("VERSION_NAME")
val versionCodeProvider = requireMetadata("VERSION_CODE")
val libcoreAarFile = layout.projectDirectory.file("libs/libcore.aar").asFile
val checkLibcoreAar = tasks.register("checkLibcoreAar") {
    description = "Checks that the Android libcore AAR is present."
    doFirst {
        if (!libcoreAarFile.isFile) {
            error("Missing Android libcore aar '${libcoreAarFile.path}'. Build it first: make libcore_android.")
        }
    }
}

val bundledAssetFiles = listOf("geoip.tgz", "geosite.tgz")
val bundledAssetsDir = layout.projectDirectory.dir("src/jvmMain/composeResources/files/sing-box").asFile
val warnMissingAssets = tasks.register("warnMissingBundledAssets") {
    doFirst {
        val missing = bundledAssetFiles.filterNot { File(bundledAssetsDir, it).isFile }
        if (missing.isNotEmpty()) {
            logger.warn("Missing bundled route assets in '${bundledAssetsDir.path}': ${missing.joinToString()}")
        }
    }
}

tasks.matching { it.name.startsWith("compile") }.configureEach {
    if (name.contains("Android", ignoreCase = true)) dependsOn(checkLibcoreAar)
    dependsOn(warnMissingAssets)
}

buildkonfig {
    packageName = "fr.husi"
    exposeObjectWithName = "BuildConfig"
    defaultConfigs {
        buildConfigField(STRING, "VERSION_NAME", versionNameProvider.get(), const = true)
        buildConfigField(INT, "VERSION_CODE", versionCodeProvider.get(), const = true)
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        freeCompilerArgs.add("-Xname-based-destructuring=complete")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }

    android {
        namespace = "fr.husi.lib"
        buildToolsVersion = "37.0.0"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 24
        androidResources { enable = true }
        lint {
            checkOnly += "NewApi"
            abortOnError = true
        }
    }

    // jvmMain contains native services shared by the Android target. The JVM
    // target remains only as the source-set owner; no desktop application is built.
    jvm("desktop")

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("jvm") {
                withJvm()
                withCompilations { it.target.platformType == org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.androidJvm }
            }
        }
    }

    sourceSets {
        getByName("commonMain") {
            dependencies {
                implementation(project(":proto"))
                implementation(libs.androidx.datastore.preferences.core)
                implementation(libs.jetbrains.compose.ui)
                implementation(libs.jetbrains.compose.foundation)
                implementation(libs.jetbrains.compose.material3)
                implementation(libs.jetbrains.compose.material3.adaptive.navigation.suite)
                implementation(libs.jetbrains.compose.components.resources)
                implementation(libs.jetbrains.compose.ui.tooling.preview)
                implementation(libs.jetbrains.lifecycle.runtime.compose)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.datetime)
                implementation(libs.kotlinx.collections.immutable)
                implementation(libs.fastscroller.core)
                implementation(libs.haze.blur.material3)
                implementation(libs.libghostty.compose)
                implementation(libs.aboutlibraries.compose.m3)
                implementation(project(":library:ComposePreference"))
                implementation(project.dependencies.platform(libs.koin.bom))
                implementation(libs.koin.compose.viewmodel)
                implementation(libs.koin.compose.navigation3)
                implementation(libs.jetbrains.lifecycle.viewmodel.navigation3)
                implementation(libs.jetbrains.navigation3.ui)
            }
        }
        getByName("jvmMain") {
            dependencies {
                implementation(libs.okhttp)
                implementation(libs.retrofit)
                implementation(libs.retrofit.converter.kotlinx.serialization)
                implementation(libs.jetbrains.compose.animation.graphics)
                implementation(libs.androidx.datastore.preferences)
                implementation(libs.androidx.sqlite.bundled)
                implementation(libs.androidx.room.runtime)
                implementation(libs.ini4j)
                implementation(libs.okio)
                implementation(libs.bcprov)
                implementation(libs.bctls)
                implementation(libs.filekit.dialogs.compose)
                implementation(libs.zxing.core)
                implementation(libs.kpuri)
                implementation(libs.yan)
                implementation(project(":library:DragDropSwipeLazyColumn"))
            }
        }
        getByName("androidMain") {
            languageSettings.optIn("androidx.tv.material3.ExperimentalTvMaterial3Api")
            dependencies {
                implementation(fileTree("libs") { include("*.aar") })
                implementation(libs.kotlinx.coroutines.android)
                implementation(libs.androidx.appcompat)
                implementation(libs.androidx.work.multiprocess)
                implementation(libs.androidx.compose.ui.tooling)
                implementation(libs.androidx.activity.compose)
                implementation(libs.koin.android)
                implementation(libs.shizuku.api)
                implementation(libs.shizuku.provider)
                implementation(libs.hidden.api.bypass)
                implementation(libs.accompanist.drawablepainter)
                implementation(libs.androidx.camera.lifecycle)
                implementation(libs.androidx.camera.camera2)
                implementation(libs.androidx.camera.compose)
                implementation(libs.androidx.concurrent.futures.ktx)
                implementation(libs.smali.dexlib2.get().toString()) { exclude(group = "com.google.guava", module = "guava") }
                implementation(libs.process.phoenix)
                implementation(libs.androidx.tv.material)
            }
        }
        getByName("commonTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("jvmTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.mockk)
            implementation(project.dependencies.platform(libs.junit.bom))
            implementation(libs.junit.jupiter.api)
            runtimeOnly(libs.junit.platform.launcher)
            runtimeOnly(libs.junit.jupiter.engine)
        }
    }
}

compose.resources { packageOfResClass = "fr.husi.resources" }

aboutLibraries {
    offlineMode = true
    collect { configPath = layout.projectDirectory.dir("src/commonMain/aboutlibraries").asFile }
    export {
        variant = "android"
        outputFile = file("src/androidMain/composeResources/files/aboutlibraries.json")
    }
}

ksp { arg("room.incremental", "true"); arg("room.schemaLocation", "${projectDir}/schemas") }
dependencies { kspAndroid(libs.androidx.room.compiler) }

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.freeCompilerArgs.add("-Xname-based-destructuring=complete")
}
