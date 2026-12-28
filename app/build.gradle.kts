plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.detekt)
}

/**
 * The release workflow sets VERSION_TAG to the pushed tag, vX.Y.Z. It becomes versionName X.Y.Z
 * and versionCode X * 10000 + Y * 100 + Z, so Y and Z must stay below 100.
 */
fun versionFromTag(tag: String): Pair<String, Int> {
    val match =
        requireNotNull(Regex("""v(0|[1-9]\d{0,3})\.(0|[1-9]\d?)\.(0|[1-9]\d?)""").matchEntire(tag)) {
            "VERSION_TAG must look like vX.Y.Z with Y and Z below 100, but is $tag"
        }
    val (major, minor, patch) = match.destructured.toList().map(String::toInt)
    val code = major * 10_000 + minor * 100 + patch
    // 1 belongs to builds without a tag.
    require(code >= 2) { "VERSION_TAG $tag gives versionCode $code, but it must be at least 2" }
    return "$major.$minor.$patch" to code
}

// Builds without a tag, such as local builds and CI, are 0.0.0-dev.
val appVersion =
    providers
        .environmentVariable("VERSION_TAG")
        .orNull
        ?.takeIf(String::isNotEmpty)
        ?.let(::versionFromTag) ?: ("0.0.0-dev" to 1)

android {
    namespace = "dev.pbaetz.hotspotautomation"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "dev.pbaetz.hotspotautomation"
        minSdk = 36
        targetSdk = 37
        versionName = appVersion.first
        versionCode = appVersion.second

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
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
    testOptions {
        // Robolectric reads the manifest and the resources from there.
        unitTests.isIncludeAndroidResources = true
    }
}

// The exported schemas are checked in, so that migrations can be tested against them.
room3 {
    schemaDirectory("$projectDir/schemas")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

// On its own, the detekt task has no type resolution, so it silently skips many active rules, and
// it leaves out androidTest. Let it run the type-resolving tasks for all source sets instead.
tasks.detekt {
    setSource(files())
    dependsOn(tasks.detektMain, tasks.detektTest)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.hilt.android)
    ksp(libs.androidx.room.compiler)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
