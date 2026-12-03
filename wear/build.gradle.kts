import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

/** Reads from local.properties first, then the environment (used by GitHub Actions). */
fun secret(name: String): String = localProps.getProperty(name) ?: System.getenv(name) ?: ""

// Release signing. A release build must be signed with the real release keystore; it never
// falls back to the debug key silently. For a local test of a release build without the
// keystore, opt in explicitly with `-PallowDebugSigningForRelease=true` (debug-signed APK).
val releaseSigningKeys = listOf(
    "RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD",
)
val missingReleaseSigningKeys = releaseSigningKeys.filter { secret(it).isEmpty() }
val releaseStoreFile = secret("RELEASE_STORE_FILE").takeIf { it.isNotEmpty() }?.let { file(it) }
val releaseSigningProblem: String? = when {
    missingReleaseSigningKeys.isNotEmpty() ->
        "not set: ${missingReleaseSigningKeys.joinToString()}"
    releaseStoreFile?.isFile != true ->
        "RELEASE_STORE_FILE does not point to an existing keystore file"
    else -> null
}
val allowDebugSigningForRelease =
    providers.gradleProperty("allowDebugSigningForRelease").orNull?.toBoolean() == true

android {
    namespace = "nl.silkepilon.windesheim"
    compileSdk = 37
    defaultConfig {
        applicationId = "nl.silkepilon.windesheim"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "NS_API_KEY", "\"${secret("NS_API_KEY")}\"")
    }
    signingConfigs {
        // Release keystore: provide RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD,
        // RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD via local.properties or environment variables.
        // Without them every release task fails (see releaseSigningProblem above).
        if (releaseSigningProblem == null) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = secret("RELEASE_STORE_PASSWORD")
                keyAlias = secret("RELEASE_KEY_ALIAS")
                keyPassword = secret("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = when {
                releaseSigningProblem == null -> signingConfigs.getByName("release")
                allowDebugSigningForRelease -> signingConfigs.getByName("debug")
                else -> null
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions { unitTests.isIncludeAndroidResources = false }
}

// Fail every release task (assemble, bundle, install) before it does any work when the release
// keystore is missing, unless the debug-signing opt-in was given. Debug builds are unaffected.
if (releaseSigningProblem != null) {
    if (allowDebugSigningForRelease) {
        logger.warn(
            "WARNING: release builds are signed with the DEBUG key " +
                "(-PallowDebugSigningForRelease=true). Never publish such an APK.",
        )
    } else {
        val message = "Release signing is not configured ($releaseSigningProblem). " +
            "Set RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS and " +
            "RELEASE_KEY_PASSWORD in local.properties or as environment variables, or pass " +
            "-PallowDebugSigningForRelease=true to sign a local test build with the debug key."
        tasks.configureEach {
            if (name == "preReleaseBuild") {
                doFirst { throw GradleException(message) }
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation3)
    implementation(libs.wear.tooling.preview)
    debugImplementation(libs.wear.compose.ui.tooling)
    implementation(libs.wear.input)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime)
    implementation(libs.play.services.location)
    implementation(libs.profileinstaller)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
}
