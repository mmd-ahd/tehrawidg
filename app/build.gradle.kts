import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "app.tehrawidg"
    // Current Compose needs the 37.1 APIs or newer. This doesn't change how the app behaves; targetSdk does.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "app.tehrawidg"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    androidResources {
        // English only, whatever the phone's language is.
        localeFilters += "en"
    }

    // The release key is not in the repository. Without keystore.properties the release APK stays unsigned.
    val keyFile = rootProject.file("keystore.properties")
    if (keyFile.exists()) {
        val key = Properties().apply { keyFile.inputStream().use(::load) }
        signingConfigs.create("release") {
            storeFile = file(key.getProperty("storeFile"))
            storePassword = key.getProperty("storePassword")
            keyAlias = key.getProperty("keyAlias")
            keyPassword = key.getProperty("storePassword")
            enableV3Signing = true // Allows a new key later without losing updates.
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // tools/baseline_profile.sh needs the original names, so it builds with -Pprofile.
            val isForProfile = providers.gradleProperty("profile").isPresent
            isMinifyEnabled = !isForProfile
            isShrinkResources = !isForProfile
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Scenes, palette and sprites are shared with the tools, so there is only one copy.
    sourceSets["main"].assets.directories += "$rootDir/art/app"

    buildFeatures { compose = true }

    // There is only English, so stores must not split languages into separate downloads.
    bundle { language { enableSplit = false } }

    // A list of libraries that only Google Play can read has no use in an APK from GitHub.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        warningsAsErrors = true
        // Version checks need the network and change over time. They are reviewed before each release instead.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }

    val temporaryFiles = layout.buildDirectory.dir("tmp/unitTests").get().asFile
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            // Pictures live outside the Java heap and are only freed when Java cleans up, so it has to do that regularly.
            it.maxHeapSize = "1536m"
            it.jvmArgs("-XX:G1PeriodicGCInterval=2000")
            it.environment("MALLOC_ARENA_MAX", "2")
            it.maxParallelForks = 3
            it.setForkEvery(6)
            // The temporary folder can be in memory too.
            it.systemProperty("java.io.tmpdir", temporaryFiles.path)
            it.doFirst { temporaryFiles.mkdirs() }
        }
    }
}

kotlin.compilerOptions {
    jvmTarget = JvmTarget.JVM_17
    allWarningsAsErrors = true
}

room { schemaDirectory("$projectDir/schemas") }

roborazzi { outputDir = file("src/test/screenshots") }

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    // Hilt 2.61 bundles a reader for Kotlin 2.4 metadata. Remove once Hilt reads 2.5 by itself.
    ksp(libs.kotlin.metadata.jvm)
    annotationProcessor(libs.kotlin.metadata.jvm)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime)
    implementation(libs.glance.appwidget)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.work.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
}
