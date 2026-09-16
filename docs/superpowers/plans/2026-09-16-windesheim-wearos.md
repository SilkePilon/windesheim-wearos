# Windesheim op je pols – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Wear OS 6 app for Pixel Watch 4 that shows today's Windesheim classes (room, teacher) and, for the first and last class, NS train advice with walking time, in Material 3 Expressive with dynamic colour.

**Architecture:** Single Android module `wear`. Pure-Kotlin domain (iCal parser, today planner, travel planner) with unit tests and fixtures; thin data layer (Ktor client, JSON file cache, DataStore settings); Compose for Wear OS Material 3 UI using `AppScaffold` / `ScreenScaffold` / `TransformingLazyColumn` / `EdgeButton`, navigation via Navigation 3 with swipe-to-dismiss. No backend, no Horologist.

**Tech Stack:** Kotlin 2.4.20 (AGP built-in Kotlin), AGP 9.4.0, Gradle 9.7.1, compileSdk 37 / targetSdk 36, `androidx.wear.compose:compose-material3:1.6.2`, `compose-foundation:1.6.2`, `compose-navigation3:1.6.2`, Navigation 3 `1.1.7`, Compose BOM `2026.09.00`, Ktor `3.6.0` (OkHttp engine), kotlinx-serialization `1.11.0`, DataStore Preferences `1.2.1`, WorkManager `2.11.2`, `wear-input:1.2.0`, `play-services-location:21.4.0`. Tests: JUnit 4.13.2 + Truth 1.4.5.

Spec: `docs/superpowers/specs/2026-09-16-windesheim-wearos-design.md`. Prototype (visual truth): `design/prototype/index.html`.

## Global Constraints

- `minSdk 33` (Wear OS 4+; dynamic colour needs Wear OS 6 / API 36 at runtime, falls back otherwise), `targetSdk 36`, `compileSdk 37` (Compose BOM 2026.09.00 requires API 37 + AGP ≥ 9.1). AGP 9 built-in Kotlin: no `org.jetbrains.kotlin.android` plugin; `kotlin { compilerOptions { jvmTarget } }` is a top-level block next to `android { }`.
- Only `androidx.wear.compose.material3.*` components. **Do not** add Horologist, `compose-material` (2.5) or `ScalingLazyColumn` (use `TransformingLazyColumn`).
- Exactly one `AppScaffold` (in `MainActivity`), one `ScreenScaffold` per screen; every screen passes `contentPadding` from `ScreenScaffold` into its `TransformingLazyColumn`; every list item uses `Modifier.transformedHeight(this, spec)` + `SurfaceTransformation(spec)` + `minimumVerticalContentPadding(...)`.
- Theme: `dynamicColorScheme(context) ?: WindesheimColorScheme` (seed hue 265); `motionScheme = MotionScheme.expressive()`.
- UI text in Dutch. Copy is fixed in the prototype; reuse it verbatim ("Volgende les over", "Naar huis", "Reis plannen", "Rooster koppelen", "Sleutel typen", "Via telefoon", "Vernieuwen", "Terug").
- Secrets: the NS subscription key lives in `local.properties` as `NS_API_KEY=` and is exposed through `BuildConfig.NS_API_KEY`. Never commit it. The Windesheim iCal key is user data, stored only in DataStore.
- iCal URL pattern: `https://ical.windesheim.nl/api/Rooster-v10?culture=en&key=<GUID>`; the app stores only the GUID.
- NS endpoint: `https://gateway.apiportal.ns.nl/reisinformatie-api/api/v3/trips`, header `Ocp-Apim-Subscription-Key`, max 1 request/s, cache advice 2 minutes.
- Walking time: `ceil(haversine_m × 1.3 / (4.8 km/h))` minutes; campus↔Zwolle override default 9 min.
- Commit after every task with a conventional-commit message ending in `Co-Authored-By: Claude Fable 5.1 <noreply@anthropic.com>`.
- Test command for domain code: `./gradlew :wear:testDebugUnitTest`. Build: `./gradlew :wear:assembleDebug`.

## File Structure

```
settings.gradle.kts · build.gradle.kts · gradle/libs.versions.toml · gradle.properties
wear/build.gradle.kts · wear/proguard-rules.pro
wear/src/main/AndroidManifest.xml
wear/src/main/kotlin/nl/silkepilon/windesheim/
  MainActivity.kt                 AppScaffold + theme + NavDisplay
  App.kt                          Application: creates AppGraph (manual DI)
  di/AppGraph.kt                  single place that wires clients/repos/stores
  domain/model/Lesson.kt          Lesson, DayPlan
  domain/ical/IcalParser.kt       String -> List<Lesson>
  domain/today/TodayPlanner.kt    lessons + now -> TodayState
  domain/travel/WalkTime.kt       haversine + minutes
  domain/travel/TravelPlanner.kt  trips + lessons -> TravelAdvice
  data/ical/IcalClient.kt         Ktor GET
  data/ical/LessonRepository.kt   fetch + JSON cache + Flow<List<Lesson>>
  data/ns/NsDto.kt                NS v3 trips DTOs (kotlinx-serialization)
  data/ns/NsClient.kt             Ktor GET trips
  data/ns/TravelRepository.kt     NsClient + 2-min cache
  data/settings/SettingsStore.kt  DataStore<Preferences>: icalKey, homeStation, walkMinutes, notify
  ui/theme/Theme.kt · Color.kt · Type.kt
  ui/components/HeroCard.kt · Pill.kt · LessonCard.kt · TravelLegCard.kt · ScreenTitle.kt
  ui/nav/Routes.kt                NavKey objects
  ui/today/TodayScreen.kt · TodayViewModel.kt
  ui/lesson/LessonDetailScreen.kt
  ui/week/WeekScreen.kt
  ui/travel/TravelScreen.kt · TravelViewModel.kt · TrainDetailScreen.kt
  ui/settings/SettingsScreen.kt · LinkScreen.kt · KeyInputLauncher.kt
  work/RefreshWorker.kt · DepartureNotifier.kt
wear/src/test/kotlin/nl/silkepilon/windesheim/...   unit tests mirror domain/data
wear/src/test/resources/rooster.ics                   real feed fixture (copy of docs/superpowers/rooster-fixture.ics)
wear/src/test/resources/ns-trips.json                 NS v3 fixture (written in Task 9)
```

---

### Task 0: Toolchain (JDK 17, Android SDK 36, Wear emulator)

This machine has no `java`, `adb` or Android SDK. Everything below is CLI-only.

**Files:** none in repo (adds `local.properties`, git-ignored).

- [ ] **Step 1: Install JDK 17 and unzip**

```bash
# No sudo on this machine: JDK installed as tarball instead
mkdir -p ~/.jdks && curl -sL "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse" | tar xz -C ~/.jdks
export JAVA_HOME=$(ls -d ~/.jdks/jdk-17*); export PATH=$JAVA_HOME/bin:$PATH
java -version   # expect: openjdk version "17..."
```

- [ ] **Step 2: Install Android command-line tools**

```bash
mkdir -p ~/Android/Sdk/cmdline-tools && cd /tmp
curl -LO https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
unzip -q commandlinetools-linux-*.zip -d ~/Android/Sdk/cmdline-tools
mv ~/Android/Sdk/cmdline-tools/cmdline-tools ~/Android/Sdk/cmdline-tools/latest
cat >> ~/.bashrc <<'EOF'
export ANDROID_HOME=$HOME/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator
EOF
source ~/.bashrc
```

- [ ] **Step 3: Install SDK packages and the Wear OS 6 emulator image**

```bash
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-37.0" "build-tools;37.0.0" "emulator" \
  "system-images;android-36;android-wear-signed;x86_64"
avdmanager create avd -n pixel_watch_4 -k "system-images;android-36;android-wear-signed;x86_64" -d "wearos_large_round"
```

Expected: `avdmanager list avd` shows `pixel_watch_4`.

- [ ] **Step 4: Write local.properties**

```bash
cd ~/Documents/GitHub/windesheim-wearos
printf 'sdk.dir=%s/Android/Sdk\nNS_API_KEY=\n' "$HOME" > local.properties
```

(`local.properties` is already in `.gitignore`.) Fill `NS_API_KEY` after registering at https://apiportal.ns.nl and subscribing to the product "Reisinformatie API".

---

### Task 1: Project scaffold that builds and runs one screen

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `wear/build.gradle.kts`, `wear/proguard-rules.pro`, `wear/src/main/AndroidManifest.xml`, `wear/src/main/kotlin/nl/silkepilon/windesheim/MainActivity.kt`, `wear/src/main/res/values/strings.xml`, `wear/src/test/kotlin/nl/silkepilon/windesheim/SmokeTest.kt`

**Interfaces:**
- Produces: package `nl.silkepilon.windesheim`, version catalog aliases used by every later task (`libs.wear.compose.material3`, `libs.wear.compose.foundation`, `libs.wear.compose.navigation3`, `libs.navigation3.runtime`, `libs.navigation3.ui`, `libs.ktor.client.okhttp`, `libs.ktor.client.content.negotiation`, `libs.ktor.serialization.json`, `libs.kotlinx.serialization.json`, `libs.datastore.preferences`, `libs.work.runtime`, `libs.wear.input`, `libs.play.services.location`, `libs.junit`, `libs.truth`, `libs.kotlinx.coroutines.test`).

- [ ] **Step 1: Gradle wrapper and root files**

```bash
cd ~/Documents/GitHub/windesheim-wearos
curl -LO https://services.gradle.org/distributions/gradle-9.7.1-bin.zip && unzip -q gradle-9.7.1-bin.zip -d /tmp && rm gradle-9.7.1-bin.zip
/tmp/gradle-9.7.1/bin/gradle wrapper --gradle-version 9.7.1 --distribution-type bin
```

`settings.gradle.kts`:
```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "windesheim-wearos"
include(":wear")
```

`build.gradle.kts`:
```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
```

`gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
org.gradle.configuration-cache=true
```

- [ ] **Step 2: Version catalog `gradle/libs.versions.toml`**

```toml
[versions]
agp = "9.4.0"
kotlin = "2.4.20"
composeBom = "2026.09.00"
wearCompose = "1.6.2"
navigation3 = "1.1.7"
lifecycle = "2.11.0"
activityCompose = "1.13.0"
ktor = "3.6.0"
serialization = "1.11.0"
coroutines = "1.11.0"
datastore = "1.2.1"
work = "2.11.2"
wearInput = "1.2.0"
playLocation = "21.4.0"
junit = "4.13.2"
truth = "1.4.5"

[libraries]
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
compose-ui = { group = "androidx.compose.ui", name = "ui" }
compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
compose-foundation = { group = "androidx.compose.foundation", name = "foundation" }
compose-material-icons = { group = "androidx.compose.material", name = "material-icons-core" }
activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
lifecycle-viewmodel-navigation3 = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-navigation3", version.ref = "lifecycle" }
wear-compose-material3 = { group = "androidx.wear.compose", name = "compose-material3", version.ref = "wearCompose" }
wear-compose-foundation = { group = "androidx.wear.compose", name = "compose-foundation", version.ref = "wearCompose" }
wear-compose-navigation3 = { group = "androidx.wear.compose", name = "compose-navigation3", version.ref = "wearCompose" }
wear-compose-ui-tooling = { group = "androidx.wear.compose", name = "compose-ui-tooling", version.ref = "wearCompose" }
wear-tooling-preview = { group = "androidx.wear", name = "wear-tooling-preview", version = "1.0.0" }
wear-input = { group = "androidx.wear", name = "wear-input", version.ref = "wearInput" }
navigation3-runtime = { group = "androidx.navigation3", name = "navigation3-runtime", version.ref = "navigation3" }
navigation3-ui = { group = "androidx.navigation3", name = "navigation3-ui", version.ref = "navigation3" }
ktor-client-okhttp = { group = "io.ktor", name = "ktor-client-okhttp", version.ref = "ktor" }
ktor-client-content-negotiation = { group = "io.ktor", name = "ktor-client-content-negotiation", version.ref = "ktor" }
ktor-serialization-json = { group = "io.ktor", name = "ktor-serialization-kotlinx-json", version.ref = "ktor" }
ktor-client-mock = { group = "io.ktor", name = "ktor-client-mock", version.ref = "ktor" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "serialization" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
work-runtime = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
play-services-location = { group = "com.google.android.gms", name = "play-services-location", version.ref = "playLocation" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
truth = { group = "com.google.truth", name = "truth", version.ref = "truth" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

- [ ] **Step 3: `wear/build.gradle.kts`**

```kotlin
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

android {
    namespace = "nl.silkepilon.windesheim"
    compileSdk = 37
    defaultConfig {
        applicationId = "nl.silkepilon.windesheim"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "NS_API_KEY", "\"${localProps.getProperty("NS_API_KEY", "")}\"")
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions { unitTests.isIncludeAndroidResources = false }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.navigation3)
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

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
}
```

`wear/proguard-rules.pro`:
```
-keepclassmembers class **$$serializer { *; }
-keep,includedescriptorclasses class nl.silkepilon.windesheim.**$$serializer { *; }
-keepclassmembers class nl.silkepilon.windesheim.** { *** Companion; }
```

- [ ] **Step 4: Manifest, strings, MainActivity**

`wear/src/main/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-feature android:name="android.hardware.type.watch" />
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />

    <application
        android:name=".App"
        android:label="@string/app_name"
        android:icon="@mipmap/ic_launcher"
        android:theme="@android:style/Theme.DeviceDefault">
        <uses-library android:name="com.google.android.wearable" android:required="true" />
        <meta-data android:name="com.google.android.wearable.standalone" android:value="true" />

        <activity android:name=".MainActivity" android:exported="true" android:taskAffinity="">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`wear/src/main/res/values/strings.xml`:
```xml
<resources>
    <string name="app_name">Windesheim</string>
</resources>
```

Generate a launcher icon (plain circle in primary colour) so the manifest resolves:
```bash
mkdir -p wear/src/main/res/mipmap-anydpi-v26 wear/src/main/res/drawable
cat > wear/src/main/res/drawable/ic_launcher_fg.xml <<'EOF'
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
  <path android:fillColor="#0B0B5E" android:pathData="M0,0h108v108H0z"/>
  <path android:fillColor="#A9C7FF" android:pathData="M30,34h12v40H30zM48,34h12l14,26V34h12v40H74L60,48v26H48z"/>
</vector>
EOF
cat > wear/src/main/res/mipmap-anydpi-v26/ic_launcher.xml <<'EOF'
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <background android:drawable="@drawable/ic_launcher_fg"/>
  <foreground android:drawable="@drawable/ic_launcher_fg"/>
</adaptive-icon>
EOF
```

`wear/src/main/kotlin/nl/silkepilon/windesheim/App.kt`:
```kotlin
package nl.silkepilon.windesheim

import android.app.Application
import nl.silkepilon.windesheim.di.AppGraph

class App : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}
```

`wear/src/main/kotlin/nl/silkepilon/windesheim/di/AppGraph.kt` (grows in later tasks):
```kotlin
package nl.silkepilon.windesheim.di

import android.content.Context

class AppGraph(val context: Context)
```

`wear/src/main/kotlin/nl/silkepilon/windesheim/MainActivity.kt`:
```kotlin
package nl.silkepilon.windesheim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.dynamicColorScheme
import androidx.wear.compose.material3.ColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val scheme = dynamicColorScheme(LocalContext.current) ?: ColorScheme()
            MaterialTheme(colorScheme = scheme) {
                AppScaffold {
                    ScreenScaffold {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Windesheim")
                        }
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 5: Smoke unit test**

`wear/src/test/kotlin/nl/silkepilon/windesheim/SmokeTest.kt`:
```kotlin
package nl.silkepilon.windesheim

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmokeTest {
    @Test fun `truth works`() { assertThat(1 + 1).isEqualTo(2) }
}
```

- [ ] **Step 6: Build, test, run on emulator**

```bash
./gradlew :wear:testDebugUnitTest :wear:assembleDebug
```
Expected: `BUILD SUCCESSFUL`, 1 test passed.

```bash
emulator -avd pixel_watch_4 -no-snapshot-load &   # wait for boot (~60 s)
adb wait-for-device
./gradlew :wear:installDebug
adb shell am start -n nl.silkepilon.windesheim/.MainActivity
adb exec-out screencap -p > /tmp/wear-01.png
```
Expected: black screen, curved time at top, "Windesheim" centred.

- [ ] **Step 7: Commit**

```bash
git add -A && git commit -m "feat: scaffold Wear OS Material 3 project

Co-Authored-By: Claude Fable 5.1 <noreply@anthropic.com>"
```

---

### Task 2: Domain model + iCal parser (TDD against the real feed)

**Files:**
- Create: `wear/src/main/kotlin/nl/silkepilon/windesheim/domain/model/Lesson.kt`
- Create: `wear/src/main/kotlin/nl/silkepilon/windesheim/domain/ical/IcalParser.kt`
- Create: `wear/src/test/resources/rooster.ics` (copy of `docs/superpowers/rooster-fixture.ics`)
- Test: `wear/src/test/kotlin/nl/silkepilon/windesheim/domain/ical/IcalParserTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @Serializable data class Lesson(
      val uid: String, val start: Long, val end: Long,   // epoch millis, Europe/Amsterdam wall time converted
      val name: String, val room: String, val teacher: String,
      val classGroup: String, val module: String, val allDay: Boolean)
  object IcalParser { fun parse(ics: String): List<Lesson> }   // sorted by start; all-day events kept with allDay=true
  ```

- [ ] **Step 1: Copy fixture**

```bash
mkdir -p wear/src/test/resources && cp docs/superpowers/rooster-fixture.ics wear/src/test/resources/rooster.ics
```

- [ ] **Step 2: Write the failing tests**

`wear/src/test/kotlin/nl/silkepilon/windesheim/domain/ical/IcalParserTest.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.ical

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class IcalParserTest {
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun millis(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()

    @Test fun `parses all 175 events`() {
        assertThat(IcalParser.parse(ics)).hasSize(175)
    }

    @Test fun `timed lesson has room teacher class module and stripped name`() {
        val l = IcalParser.parse(ics).first { it.start == millis("2026-09-22T08:30") }
        assertThat(l.end).isEqualTo(millis("2026-09-22T10:30"))
        assertThat(l.name).isEqualTo("BC1 1.1a")
        assertThat(l.room).isEqualTo("T4.03")
        assertThat(l.teacher).isEqualTo("R Hulsing")
        assertThat(l.classGroup).isEqualTo("ICTBC1c")
        assertThat(l.module).isEqualTo("Basisconcepten ICT 1")
        assertThat(l.allDay).isFalse()
    }

    @Test fun `all-day event is flagged and has no room`() {
        val free = IcalParser.parse(ics).first { it.name == "College free" }
        assertThat(free.allDay).isTrue()
        assertThat(free.room).isEmpty()
    }

    @Test fun `result is sorted by start`() {
        val starts = IcalParser.parse(ics).map { it.start }
        assertThat(starts).isInOrder()
    }

    @Test fun `unfolds continuation lines in description`() {
        val l = IcalParser.parse(ics).first { it.start == millis("2026-09-23T14:30") }
        assertThat(l.teacher).isEqualTo("MF Reuvers")
        assertThat(l.classGroup).isEqualTo("ICTBC1c1")
    }
}
```

- [ ] **Step 3: Run, expect compile failure**

```bash
./gradlew :wear:testDebugUnitTest --tests '*IcalParserTest*'
```
Expected: FAIL, `Unresolved reference: IcalParser`.

- [ ] **Step 4: Implement model and parser**

`domain/model/Lesson.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Lesson(
    val uid: String,
    val start: Long,
    val end: Long,
    val name: String,
    val room: String,
    val teacher: String,
    val classGroup: String,
    val module: String,
    val allDay: Boolean,
) {
    /** "T4.03" -> "T", "4"; "G1 en G2 TC" -> "G", "" */
    val building: String get() = room.firstOrNull { it.isLetter() }?.toString() ?: ""
    val floor: String get() = room.drop(1).takeWhile { it.isDigit() }
}
```

`domain/ical/IcalParser.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.ical

import nl.silkepilon.windesheim.domain.model.Lesson
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object IcalParser {
    private val zone: ZoneId = ZoneId.of("Europe/Amsterdam")
    private val dateTime = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val date = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun parse(ics: String): List<Lesson> {
        val lines = unfold(ics)
        val events = mutableListOf<Lesson>()
        var props: MutableMap<String, String>? = null
        for (line in lines) {
            when {
                line == "BEGIN:VEVENT" -> props = mutableMapOf()
                line == "END:VEVENT" -> { props?.let { events += toLesson(it) }; props = null }
                props != null -> {
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).substringBefore(';')
                        props[key] = line.substring(idx + 1)
                    }
                }
            }
        }
        return events.sortedBy { it.start }
    }

    /** RFC 5545 line unfolding: a line starting with a space continues the previous one. */
    private fun unfold(ics: String): List<String> {
        val out = mutableListOf<String>()
        for (raw in ics.lineSequence()) {
            val l = raw.trimEnd('\r')
            if (l.startsWith(" ") && out.isNotEmpty()) out[out.lastIndex] = out.last() + l.substring(1)
            else out += l
        }
        return out
    }

    private fun toLesson(p: Map<String, String>): Lesson {
        val startRaw = p["DTSTART"] ?: ""
        val endRaw = p["DTEND"] ?: startRaw
        val allDay = !startRaw.contains('T')
        val desc = p["DESCRIPTION"] ?: ""
        return Lesson(
            uid = p["UID"] ?: "",
            start = toMillis(startRaw),
            end = toMillis(endRaw),
            name = (p["SUMMARY"] ?: "").removeSuffix(" , .").trim(),
            room = (p["LOCATION"] ?: "").trim(),
            teacher = field(desc, "Teacher(s):"),
            classGroup = (p["CATEGORIES"] ?: "").trim().ifEmpty { field(desc, "Class:") },
            module = field(desc, "OE/EvL/UoE:").substringBefore('|').trim(),
            allDay = allDay,
        )
    }

    /** DESCRIPTION is "Time: ...\n\nRoom: ...\n\nTeacher(s): ...\n\n..." with literal \n. */
    private fun field(desc: String, label: String): String =
        desc.split("\\n").map { it.trim() }.firstOrNull { it.startsWith(label) }
            ?.removePrefix(label)?.trim() ?: ""

    private fun toMillis(v: String): Long =
        if (v.contains('T')) LocalDateTime.parse(v, dateTime).atZone(zone).toInstant().toEpochMilli()
        else LocalDate.parse(v, date).atStartOfDay(zone).toInstant().toEpochMilli()
}
```

- [ ] **Step 5: Run tests, expect pass**

```bash
./gradlew :wear:testDebugUnitTest --tests '*IcalParserTest*'
```
Expected: 5 tests PASS.

- [ ] **Step 6: Commit**

```bash
git add wear/src && git commit -m "feat: Lesson model and iCal parser with real-feed fixture

Co-Authored-By: Claude Fable 5.1 <noreply@anthropic.com>"
```

---

### Task 3: TodayPlanner (pure domain)

**Files:**
- Create: `wear/src/main/kotlin/nl/silkepilon/windesheim/domain/today/TodayPlanner.kt`
- Test: `wear/src/test/kotlin/nl/silkepilon/windesheim/domain/today/TodayPlannerTest.kt`

**Interfaces:**
- Consumes: `Lesson` (Task 2).
- Produces:
  ```kotlin
  data class TodayState(
      val date: LocalDate, val lessons: List<Lesson>,            // timed lessons of that day, sorted
      val current: Lesson?, val next: Lesson?, val first: Lesson?, val last: Lesson?,
      val minutesToNext: Int?, val currentProgress: Float?,       // 0..1 while a lesson runs
      val freeDayLabel: String?)                                   // "College free" etc. when only an all-day event
  object TodayPlanner { fun plan(all: List<Lesson>, now: Long, zone: ZoneId = Europe/Amsterdam): TodayState
                        fun week(all: List<Lesson>, anyDayInWeek: Long, zone: ZoneId = ...): List<TodayState> } // Mon..Fri
  ```

- [ ] **Step 1: Write failing tests**

`TodayPlannerTest.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.today

import com.google.common.truth.Truth.assertThat
import nl.silkepilon.windesheim.domain.ical.IcalParser
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TodayPlannerTest {
    private val all = IcalParser.parse(javaClass.getResource("/rooster.ics")!!.readText())
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()

    @Test fun `wednesday 14-07 has current lesson and next in 23 min`() {
        val s = TodayPlanner.plan(all, at("2026-09-23T14:07"))
        assertThat(s.lessons.map { it.name }).containsExactly("BC1 1.2a", "BC1 SB-PL-Leerteam", "BC1 1.2b").inOrder()
        assertThat(s.current?.name).isEqualTo("BC1 1.2a")
        assertThat(s.next?.name).isEqualTo("BC1 SB-PL-Leerteam")
        assertThat(s.minutesToNext).isEqualTo(23)
        assertThat(s.currentProgress).isWithin(0.01f).of(157f / 180f)
        assertThat(s.first?.name).isEqualTo("BC1 1.2a")
        assertThat(s.last?.name).isEqualTo("BC1 1.2b")
    }

    @Test fun `before first lesson there is no current`() {
        val s = TodayPlanner.plan(all, at("2026-09-23T07:00"))
        assertThat(s.current).isNull()
        assertThat(s.next?.name).isEqualTo("BC1 1.2a")
        assertThat(s.minutesToNext).isEqualTo(270)
    }

    @Test fun `after last lesson next is null`() {
        val s = TodayPlanner.plan(all, at("2026-09-23T17:00"))
        assertThat(s.current).isNull(); assertThat(s.next).isNull(); assertThat(s.minutesToNext).isNull()
    }

    @Test fun `free day exposes label and no lessons`() {
        val s = TodayPlanner.plan(all, at("2026-02-24T10:00"))
        assertThat(s.lessons).isEmpty()
        assertThat(s.freeDayLabel).isEqualTo("College free")
    }

    @Test fun `week returns monday to friday`() {
        val w = TodayPlanner.week(all, at("2026-09-23T12:00"))
        assertThat(w.map { it.date.dayOfWeek.value }).containsExactly(1, 2, 3, 4, 5).inOrder()
        assertThat(w[0].lessons).isEmpty()
        assertThat(w[3].lessons.map { it.name }).containsExactly("BC1 1.3a", "BC1 1.3b").inOrder()
    }
}
```

- [ ] **Step 2: Run, expect failure** — `./gradlew :wear:testDebugUnitTest --tests '*TodayPlannerTest*'` → `Unresolved reference: TodayPlanner`.

- [ ] **Step 3: Implement**

`domain/today/TodayPlanner.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.today

import nl.silkepilon.windesheim.domain.model.Lesson
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class TodayState(
    val date: LocalDate,
    val lessons: List<Lesson>,
    val current: Lesson?,
    val next: Lesson?,
    val first: Lesson?,
    val last: Lesson?,
    val minutesToNext: Int?,
    val currentProgress: Float?,
    val freeDayLabel: String?,
)

object TodayPlanner {
    val defaultZone: ZoneId = ZoneId.of("Europe/Amsterdam")

    fun plan(all: List<Lesson>, now: Long, zone: ZoneId = defaultZone): TodayState {
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return planFor(all, date, now, zone)
    }

    fun week(all: List<Lesson>, anyDayInWeek: Long, zone: ZoneId = defaultZone): List<TodayState> {
        val monday = Instant.ofEpochMilli(anyDayInWeek).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0..4).map { planFor(all, monday.plusDays(it.toLong()), anyDayInWeek, zone) }
    }

    private fun planFor(all: List<Lesson>, date: LocalDate, now: Long, zone: ZoneId): TodayState {
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val onDay = all.filter { it.start in dayStart until dayEnd }
        val lessons = onDay.filter { !it.allDay }.sortedBy { it.start }
        val current = lessons.firstOrNull { now in it.start until it.end }
        val next = lessons.firstOrNull { it.start > now }
        return TodayState(
            date = date,
            lessons = lessons,
            current = current,
            next = next,
            first = lessons.firstOrNull(),
            last = lessons.lastOrNull(),
            minutesToNext = next?.let { ((it.start - now) / 60_000L).toInt() },
            currentProgress = current?.let { (now - it.start).toFloat() / (it.end - it.start) },
            freeDayLabel = if (lessons.isEmpty()) onDay.firstOrNull { it.allDay }?.name else null,
        )
    }
}
```

- [ ] **Step 4: Run tests, expect 5 PASS.**

- [ ] **Step 5: Commit** — `git commit -am "feat: TodayPlanner computes current/next/first/last lesson"` (with co-author trailer).

---

### Task 4: Settings store + lesson repository with cache

**Files:**
- Create: `data/settings/SettingsStore.kt`, `data/ical/IcalClient.kt`, `data/ical/LessonRepository.kt`
- Modify: `di/AppGraph.kt`
- Test: `wear/src/test/kotlin/nl/silkepilon/windesheim/data/ical/LessonRepositoryTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  class SettingsStore(context) {
      val settings: Flow<Settings>; suspend fun update(block: (Settings) -> Settings) }
  @Serializable data class Settings(val icalKey: String = "", val homeStation: String = "AMF", val homeStationName: String = "Amersfoort Centraal",
      val schoolStation: String = "ZL", val campusWalkMinutes: Int = 9, val homeWalkMinutes: Int = 10,
      val notifyDeparture: Boolean = true, val dynamicColor: Boolean = true)
  fun interface IcalClient { suspend fun fetch(key: String): String }           // returns raw .ics text, throws on HTTP error
  class KtorIcalClient(http: HttpClient) : IcalClient
  class LessonRepository(client: IcalClient, cacheFile: File, clock: () -> Long = System::currentTimeMillis) {
      val lessons: StateFlow<List<Lesson>>; val lastUpdated: StateFlow<Long?>
      suspend fun refresh(key: String, force: Boolean = false): Result<Int>   // Int = number of lessons; skips network if cache < 30 min and !force
      suspend fun loadCache() }
  ```

- [ ] **Step 1: Failing repository test (uses fake client + temp file)**

```kotlin
package nl.silkepilon.windesheim.data.ical

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LessonRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()

    @Test fun `refresh parses, caches and reloads`() = runTest {
        var calls = 0
        val repo = LessonRepository({ calls++; ics }, tmp.newFile("cache.json"), clock = { 1_000_000L })
        assertThat(repo.refresh("k").getOrThrow()).isEqualTo(175)
        assertThat(repo.lessons.value).hasSize(175)
        val second = LessonRepository({ error("no network") }, java.io.File(tmp.root, "cache.json"), clock = { 1_000_000L })
        second.loadCache()
        assertThat(second.lessons.value).hasSize(175)
        assertThat(second.lastUpdated.value).isEqualTo(1_000_000L)
        assertThat(calls).isEqualTo(1)
    }

    @Test fun `refresh is skipped when cache is fresh unless forced`() = runTest {
        var calls = 0
        val f = tmp.newFile("c.json")
        val repo = LessonRepository({ calls++; ics }, f, clock = { 1_000_000L })
        repo.refresh("k"); repo.refresh("k")
        assertThat(calls).isEqualTo(1)
        repo.refresh("k", force = true)
        assertThat(calls).isEqualTo(2)
    }

    @Test fun `network failure returns failure and keeps old data`() = runTest {
        val f = tmp.newFile("c.json")
        val ok = LessonRepository({ ics }, f, clock = { 0L }); ok.refresh("k")
        val bad = LessonRepository({ throw java.io.IOException("down") }, f, clock = { 10_000_000L })
        bad.loadCache()
        assertThat(bad.refresh("k").isFailure).isTrue()
        assertThat(bad.lessons.value).hasSize(175)
    }

    @Test fun `empty feed counts as invalid key`() = runTest {
        val repo = LessonRepository({ "BEGIN:VCALENDAR\nEND:VCALENDAR" }, tmp.newFile("c.json"))
        val r = repo.refresh("bad")
        assertThat(r.exceptionOrNull()).isInstanceOf(InvalidKeyException::class.java)
    }
}
```

- [ ] **Step 2: Run, expect `Unresolved reference: LessonRepository`.**

- [ ] **Step 3: Implement**

`data/ical/IcalClient.kt`:
```kotlin
package nl.silkepilon.windesheim.data.ical

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

fun interface IcalClient { suspend fun fetch(key: String): String }

class InvalidKeyException(msg: String) : Exception(msg)

class KtorIcalClient(private val http: HttpClient) : IcalClient {
    override suspend fun fetch(key: String): String {
        val res = http.get("https://ical.windesheim.nl/api/Rooster-v10") {
            url.parameters.append("culture", "en"); url.parameters.append("key", key)
        }
        if (!res.status.isSuccess()) throw InvalidKeyException("HTTP ${res.status.value}")
        return res.bodyAsText()
    }
}
```

`data/ical/LessonRepository.kt`:
```kotlin
package nl.silkepilon.windesheim.data.ical

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nl.silkepilon.windesheim.domain.ical.IcalParser
import nl.silkepilon.windesheim.domain.model.Lesson
import java.io.File

@Serializable private data class Cache(val updatedAt: Long, val lessons: List<Lesson>)

class LessonRepository(
    private val client: IcalClient,
    private val cacheFile: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _lessons = MutableStateFlow<List<Lesson>>(emptyList())
    private val _lastUpdated = MutableStateFlow<Long?>(null)
    val lessons: StateFlow<List<Lesson>> = _lessons
    val lastUpdated: StateFlow<Long?> = _lastUpdated

    suspend fun loadCache() = withContext(Dispatchers.IO) {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return@withContext
        runCatching { json.decodeFromString<Cache>(cacheFile.readText()) }.getOrNull()?.let {
            _lessons.value = it.lessons; _lastUpdated.value = it.updatedAt
        }
    }

    suspend fun refresh(key: String, force: Boolean = false): Result<Int> {
        val last = _lastUpdated.value
        if (!force && last != null && clock() - last < FRESH_MS && _lessons.value.isNotEmpty()) {
            return Result.success(_lessons.value.size)
        }
        return runCatching {
            val parsed = IcalParser.parse(client.fetch(key))
            if (parsed.isEmpty()) throw InvalidKeyException("Feed contains no events")
            val now = clock()
            withContext(Dispatchers.IO) { cacheFile.writeText(json.encodeToString(Cache(now, parsed))) }
            _lessons.value = parsed; _lastUpdated.value = now
            parsed.size
        }
    }

    companion object { const val FRESH_MS = 30 * 60 * 1000L }
}
```

`data/settings/SettingsStore.kt`:
```kotlin
package nl.silkepilon.windesheim.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Settings(
    val icalKey: String = "",
    val homeStation: String = "AMF",
    val homeStationName: String = "Amersfoort Centraal",
    val schoolStation: String = "ZL",
    val campusWalkMinutes: Int = 9,
    val homeWalkMinutes: Int = 10,
    val notifyDeparture: Boolean = true,
    val dynamicColor: Boolean = true,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val key = stringPreferencesKey("settings_json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        p[key]?.let { runCatching { json.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
    }

    suspend fun update(block: (Settings) -> Settings) {
        context.dataStore.edit { p ->
            val cur = p[key]?.let { runCatching { json.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
            p[key] = json.encodeToString(block(cur))
        }
    }
}
```

`di/AppGraph.kt` (replace):
```kotlin
package nl.silkepilon.windesheim.di

import android.content.Context
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import nl.silkepilon.windesheim.data.ical.KtorIcalClient
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.SettingsStore
import java.io.File

class AppGraph(val context: Context) {
    val http: HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }
    val settings = SettingsStore(context)
    val lessons = LessonRepository(KtorIcalClient(http), File(context.filesDir, "lessons.json"))
}
```

- [ ] **Step 4: Run all unit tests → 10 PASS. Build → success.**

- [ ] **Step 5: Commit** — `feat: settings store and cached lesson repository`.

---

### Task 5: Theme + reusable components (HeroCard, Pill, LessonCard, ScreenTitle)

Visual truth: `design/prototype/style.css` (`.hero-card`, `.pill`, `.card`, `.screen-title`) and `design/screenshots/01-home.png`.

**Files:**
- Create: `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/components/ScreenTitle.kt`, `ui/components/HeroCard.kt`, `ui/components/Pill.kt`, `ui/components/LessonCard.kt`, `ui/components/Previews.kt`
- Modify: `MainActivity.kt` (use `WindesheimTheme`)

**Interfaces:**
- Produces:
  ```kotlin
  @Composable fun WindesheimTheme(dynamic: Boolean = true, content: @Composable () -> Unit)
  @Composable fun ScreenTitle(text: String, modifier: Modifier = Modifier)
  @Composable fun HeroCard(label: String, value: String, unit: String, footer: String,
                           progress: Float?, icon: ImageVector, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)
  @Composable fun Pill(icon: ImageVector, text: String, colors: PillColors = PillColors.Tertiary, modifier: Modifier = Modifier)
  enum class PillColors { Tertiary, Secondary }
  @Composable fun LessonCard(lesson: Lesson, state: LessonCardState, progress: Float?, transformation: SurfaceTransformation, modifier: Modifier, onClick: () -> Unit)
  enum class LessonCardState { Past, Current, Upcoming }
  fun Long.toHm(): String   // "08:30" in Europe/Amsterdam
  ```

- [ ] **Step 1: Colour fallback and theme**

`ui/theme/Color.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme

/** Fallback when dynamicColorScheme() is null (pre-Wear OS 6). Seed hue 265, mirrors prototype oklch values. */
val WindesheimColorScheme = ColorScheme(
    primary = Color(0xFFB9C3FF), primaryDim = Color(0xFF8E9BFF), onPrimary = Color(0xFF1B2470),
    primaryContainer = Color(0xFF3B4796), onPrimaryContainer = Color(0xFFE2E6FF),
    secondary = Color(0xFFC4C6DC), secondaryDim = Color(0xFFA0A3BA), onSecondary = Color(0xFF2E3042),
    secondaryContainer = Color(0xFF444659), onSecondaryContainer = Color(0xFFE0E1F7),
    tertiary = Color(0xFFF0B3FF), tertiaryDim = Color(0xFFD48DE8), onTertiary = Color(0xFF4A1D5C),
    tertiaryContainer = Color(0xFF63357A), onTertiaryContainer = Color(0xFFFAD8FF),
    error = Color(0xFFFFB4AB), errorDim = Color(0xFFE5877E), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color.Black, onBackground = Color(0xFFF2F0FF),
    surfaceContainerLow = Color(0xFF15151C), surfaceContainer = Color(0xFF1E1E27), surfaceContainerHigh = Color(0xFF2B2B36),
    onSurface = Color(0xFFF2F0FF), onSurfaceVariant = Color(0xFFC5C4D6),
    outline = Color(0xFF8F8FA0), outlineVariant = Color(0xFF454654),
)
```

`ui/theme/Theme.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme
import androidx.wear.compose.material3.dynamicColorScheme

@Composable
fun WindesheimTheme(dynamic: Boolean = true, content: @Composable () -> Unit) {
    val scheme = (if (dynamic) dynamicColorScheme(LocalContext.current) else null) ?: WindesheimColorScheme
    MaterialTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), content = content)
}
```

- [ ] **Step 2: Components**

`ui/components/ScreenTitle.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
    )
}

private val hm = DateTimeFormatter.ofPattern("HH:mm")
fun Long.toHm(): String = Instant.ofEpochMilli(this).atZone(ZoneId.of("Europe/Amsterdam")).format(hm)
```

`ui/components/HeroCard.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.*

@Composable
fun HeroCard(
    label: String, value: String, unit: String, footer: String,
    progress: Float?, icon: ImageVector,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(34.dp)
    val blob = Brush.radialGradient(
        listOf(c.primary.copy(alpha = 0.35f), c.primaryContainer.copy(alpha = 0f)),
        center = Offset(40f, 260f), radius = 320f,
    )
    Card(
        onClick = onClick ?: {}, enabled = onClick != null, shape = shape,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(blob).padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onPrimaryContainer.copy(alpha = .8f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, style = MaterialTheme.typography.numeralExtraLarge, fontWeight = FontWeight.Bold)
                    Text(unit, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                }
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress ?: 0f }, strokeWidth = 7.dp, modifier = Modifier.fillMaxSize(),
                        colors = ProgressIndicatorDefaults.colors(indicatorColor = c.primary, trackColor = c.onPrimaryContainer.copy(alpha = .18f)),
                    )
                    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
            Text(footer, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                 color = c.onPrimaryContainer.copy(alpha = .8f), maxLines = 1)
        }
    }
}
```

`ui/components/Pill.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

enum class PillColors { Tertiary, Secondary }

@Composable
fun Pill(icon: ImageVector, text: String, colors: PillColors = PillColors.Tertiary, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (colors) {
        PillColors.Tertiary -> c.tertiaryContainer to c.onTertiaryContainer
        PillColors.Secondary -> c.secondaryContainer to c.onSecondaryContainer
    }
    Row(
        modifier.heightIn(min = 52.dp).background(bg, CircleShape).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
```

`ui/components/LessonCard.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.*
import nl.silkepilon.windesheim.domain.model.Lesson

enum class LessonCardState { Past, Current, Upcoming }

@Composable
fun LessonCard(
    lesson: Lesson, state: LessonCardState, progress: Float?,
    transformation: SurfaceTransformation, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val colors = if (state == LessonCardState.Current)
        CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer)
    else CardDefaults.cardColors()
    Card(onClick = onClick, colors = colors, transformation = transformation,
         modifier = modifier.fillMaxWidth().alpha(if (state == LessonCardState.Past) 0.55f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(46.dp)) {
                Text(lesson.start.toHm(), style = MaterialTheme.typography.numeralSmall, fontWeight = FontWeight.Bold)
                Text(lesson.end.toHm(), style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = .7f))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(lesson.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("${lesson.room} · ${lesson.teacher}", style = MaterialTheme.typography.labelMedium,
                     color = LocalContentColor.current.copy(alpha = .75f), maxLines = 1)
                if (state == LessonCardState.Current && progress != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
            when (state) {
                LessonCardState.Past -> Icon(Icons.Filled.Check, null, tint = c.primaryDim)
                LessonCardState.Current -> Text("nu", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                LessonCardState.Upcoming -> Icon(Icons.Filled.KeyboardArrowRight, null)
            }
        }
    }
}
```

`ui/components/Previews.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.runtime.Composable
import androidx.wear.tooling.preview.devices.WearDevices
import androidx.compose.ui.tooling.preview.Preview
import nl.silkepilon.windesheim.ui.theme.WindesheimTheme

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true)
@Composable
fun HeroCardPreview() {
    WindesheimTheme(dynamic = false) {
        HeroCard("Volgende les over", "23", "min", "Leerteam · 14:30 – 15:30", 0.62f, Icons.Filled.DirectionsWalk)
    }
}
```

- [ ] **Step 3: Replace the placeholder theme in `MainActivity.kt`** — wrap `AppScaffold` in `WindesheimTheme { ... }` and delete the inline `dynamicColorScheme` lines. Build: `./gradlew :wear:assembleDebug` → success. (Compose `Icons.Filled.DirectionsWalk` needs `material-icons-core`; if it does not resolve, add `androidx.compose.material:material-icons-extended:1.7.8` to the catalog as `compose-material-icons-extended` and to dependencies.)

- [ ] **Step 4: Commit** — `feat: theme with dynamic colour fallback and hero/pill/lesson components`.

---

### Task 6: TodayScreen + ViewModel (home)

Visual truth: `design/screenshots/01-home.png`, `02-home-list.png`.

**Files:**
- Create: `ui/today/TodayViewModel.kt`, `ui/today/TodayScreen.kt`
- Modify: `MainActivity.kt` (show `TodayScreen` inside `AppScaffold`)
- Test: `wear/src/test/kotlin/nl/silkepilon/windesheim/ui/today/TodayViewModelTest.kt`

**Interfaces:**
- Consumes: `LessonRepository`, `SettingsStore`, `TodayPlanner`, components from Task 5.
- Produces:
  ```kotlin
  data class TodayUi(val loading: Boolean, val needsKey: Boolean, val state: TodayState?, val error: String?, val updatedAt: Long?)
  class TodayViewModel(repo: LessonRepository, settings: SettingsStore, clock: () -> Long = System::currentTimeMillis) : ViewModel() {
      val ui: StateFlow<TodayUi>; fun refresh(force: Boolean = false) }
  @Composable fun TodayScreen(vm: TodayViewModel, onLesson: (Lesson) -> Unit, onTravel: () -> Unit, onWeek: () -> Unit, onSettings: () -> Unit)
  ```

- [ ] **Step 1: Failing ViewModel test**

```kotlin
package nl.silkepilon.windesheim.ui.today

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.Settings
import org.junit.*
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()
    private val now = LocalDateTime.parse("2026-09-23T14:07").atZone(ZoneId.of("Europe/Amsterdam")).toInstant().toEpochMilli()

    @Before fun setMain() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun resetMain() { Dispatchers.resetMain() }

    @Test fun `without key ui asks for key`() = runTest {
        val vm = TodayViewModel(LessonRepository({ ics }, tmp.newFile()), MutableStateFlow(Settings()), clock = { now })
        assertThat(vm.ui.value.needsKey).isTrue()
    }

    @Test fun `with key ui exposes today state`() = runTest {
        val vm = TodayViewModel(LessonRepository({ ics }, tmp.newFile()), MutableStateFlow(Settings(icalKey = "k")), clock = { now })
        vm.refresh()
        assertThat(vm.ui.value.state?.minutesToNext).isEqualTo(23)
        assertThat(vm.ui.value.needsKey).isFalse()
    }
}
```
For testability the ViewModel takes `settingsFlow: Flow<Settings>` (not the store). Signature:
`class TodayViewModel(repo: LessonRepository, settingsFlow: Flow<Settings>, clock: () -> Long = System::currentTimeMillis)`.

- [ ] **Step 2: Run → `Unresolved reference: TodayViewModel`.**

- [ ] **Step 3: Implement ViewModel**

```kotlin
package nl.silkepilon.windesheim.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.domain.today.TodayState

data class TodayUi(val loading: Boolean = true, val needsKey: Boolean = false, val state: TodayState? = null, val error: String? = null, val updatedAt: Long? = null)

class TodayViewModel(
    private val repo: LessonRepository,
    settingsFlow: Flow<Settings>,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val error = MutableStateFlow<String?>(null)
    private val loading = MutableStateFlow(false)
    private val tick = MutableStateFlow(clock())
    private val settings = settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val ui: StateFlow<TodayUi> = combine(repo.lessons, settings, error, loading, tick) { lessons, s, err, load, now ->
        TodayUi(
            loading = load && lessons.isEmpty(),
            needsKey = s.icalKey.isBlank(),
            state = if (lessons.isEmpty()) null else TodayPlanner.plan(lessons, now),
            error = err,
            updatedAt = repo.lastUpdated.value,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TodayUi())

    init {
        viewModelScope.launch { repo.loadCache(); refresh() }
        viewModelScope.launch { while (true) { kotlinx.coroutines.delay(30_000); tick.value = clock() } }
    }

    fun refresh(force: Boolean = false) {
        val key = settings.value.icalKey
        if (key.isBlank()) return
        viewModelScope.launch {
            loading.value = true
            repo.refresh(key, force).onFailure { error.value = it.message }.onSuccess { error.value = null }
            loading.value = false
            tick.value = clock()
        }
    }
}
```

- [ ] **Step 4: Run test → 2 PASS.**

- [ ] **Step 5: TodayScreen**

```kotlin
package nl.silkepilon.windesheim.ui.today

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.ui.components.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("EEEE d MMM", Locale("nl"))

@Composable
fun TodayScreen(vm: TodayViewModel, onLesson: (Lesson) -> Unit, onTravel: () -> Unit, onWeek: () -> Unit, onSettings: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = onTravel, buttonSize = EdgeButtonSize.Medium) {
                Icon(Icons.Filled.DirectionsWalk, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(6.dp)); Text("Reis plannen")
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            val s = ui.state
            item {
                ScreenTitle(
                    s?.date?.format(dayFmt)?.replaceFirstChar { it.titlecase() } ?: "Windesheim",
                    Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                )
            }
            when {
                ui.needsKey -> item {
                    Button(onClick = onSettings, modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                        .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(spec), icon = { Icon(Icons.Filled.Link, null) }) { Text("Rooster koppelen") }
                }
                s == null -> item { Text(if (ui.loading) "Rooster laden…" else ui.error ?: "Geen rooster", Modifier.transformedHeight(this, spec)) }
                else -> {
                    item {
                        val cur = s.current; val nxt = s.next
                        val (label, value, footer, progress) = when {
                            cur != null && nxt != null -> listOf("Volgende les over", "${s.minutesToNext}", "${nxt.name} · ${nxt.start.toHm()} – ${nxt.end.toHm()}", s.currentProgress)
                            cur != null -> listOf("Les bezig", "${((cur.end - System.currentTimeMillis()) / 60_000).toInt()}", "${cur.name} tot ${cur.end.toHm()}", s.currentProgress)
                            nxt != null -> listOf("Volgende les over", "${s.minutesToNext}", "${nxt.name} · ${nxt.start.toHm()} – ${nxt.end.toHm()}", null)
                            else -> listOf("Klaar voor vandaag", "${s.lessons.size}", "lessen gehad", 1f)
                        }
                        HeroCard(label as String, value as String, if (nxt != null || cur != null) "min" else "", footer as String,
                            progress as Float?, Icons.Filled.DirectionsWalk,
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                            onClick = (nxt ?: cur)?.let { l -> { onLesson(l) } })
                    }
                    val focus = s.next ?: s.current
                    if (focus != null) item {
                        Row(Modifier.fillMaxWidth().transformedHeight(this, spec), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(Icons.Filled.MeetingRoom, focus.room, PillColors.Tertiary, Modifier.weight(1f))
                            Pill(Icons.Filled.Person, focus.teacher, PillColors.Secondary, Modifier.weight(1.3f))
                        }
                    }
                    item {
                        ListHeader(transformation = SurfaceTransformation(spec), modifier = Modifier.transformedHeight(this, spec)
                            .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding, ListHeaderDefaults.minimumBottomListContentPadding)) {
                            Text(if (s.lessons.isEmpty()) (s.freeDayLabel ?: "Geen lessen") else "Vandaag · ${s.lessons.size} lessen")
                        }
                    }
                    items(s.lessons.size, key = { s.lessons[it].uid }) { i ->
                        val l = s.lessons[i]
                        val now = System.currentTimeMillis()
                        val state = when { now >= l.end -> LessonCardState.Past; now >= l.start -> LessonCardState.Current; else -> LessonCardState.Upcoming }
                        LessonCard(l, state, s.currentProgress, SurfaceTransformation(spec),
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)) { onLesson(l) }
                    }
                    if (s.last != null) item {
                        val c = MaterialTheme.colorScheme
                        Card(onClick = onTravel, transformation = SurfaceTransformation(spec),
                            colors = CardDefaults.cardColors(containerColor = c.tertiaryContainer, contentColor = c.onTertiaryContainer),
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Icon(Icons.Filled.Train, null, tint = c.tertiary); Spacer(Modifier.width(12.dp))
                                Column { Text("Naar huis", style = MaterialTheme.typography.titleMedium); Text("Laatste les ${s.last.end.toHm()}", style = MaterialTheme.typography.labelMedium) }
                            }
                        }
                    }
                }
            }
            item {
                Button(onClick = onWeek, modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    transformation = SurfaceTransformation(spec), colors = ButtonDefaults.filledTonalButtonColors(),
                    icon = { Icon(Icons.Filled.CalendarViewWeek, null) }) { Text("Deze week") }
            }
            item {
                Button(onClick = onSettings, modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    transformation = SurfaceTransformation(spec), colors = ButtonDefaults.filledTonalButtonColors(),
                    icon = { Icon(Icons.Filled.Settings, null) }) { Text("Instellingen") }
            }
            if (!ui.needsKey) item {
                TextButton(onClick = { vm.refresh(force = true) }, modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)) {
                    Text(ui.updatedAt?.let { "Bijgewerkt ${it.toHm()}" } ?: "Nog niet bijgewerkt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
```
Also refresh when the screen comes back to the foreground: at the top of `TodayScreen` add
```kotlin
val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
DisposableEffect(owner) {
    val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.refresh() }
    owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
}
```
(Add `androidx.lifecycle:lifecycle-runtime-compose:2.11.0` to the catalog as `lifecycle-runtime-compose` and to dependencies.)

- [ ] **Step 6: Wire in MainActivity (temporary, replaced by NavDisplay in Task 7)**

```kotlin
val graph = (application as App).graph
setContent {
    WindesheimTheme {
        AppScaffold {
            val vm: TodayViewModel = viewModel { TodayViewModel(graph.lessons, graph.settings.settings) }
            TodayScreen(vm, onLesson = {}, onTravel = {}, onWeek = {}, onSettings = {})
        }
    }
}
```
(`viewModel` from `androidx.lifecycle.viewmodel.compose.viewModel`.)

- [ ] **Step 7: Run on emulator and screenshot; put a key in DataStore for now with**
```bash
adb shell "run-as nl.silkepilon.windesheim sh -c 'echo'"   # just confirms debuggable
```
Since Settings UI comes in Task 11, temporarily seed the key in `App.onCreate` behind `if (BuildConfig.DEBUG)`: `runBlocking { graph.settings.update { it.copy(icalKey = "6015c61d-105f-48ca-aabc-d160903aa30e") } }` and **remove it in Task 11**. Compare `adb exec-out screencap -p > /tmp/wear-today.png` with `design/screenshots/01-home.png`.

- [ ] **Step 8: Commit** — `feat: Today screen with hero card, lesson list and edge button`.

---

### Task 7: Navigation 3 with swipe-to-dismiss

**Files:**
- Create: `ui/nav/Routes.kt`
- Modify: `MainActivity.kt`
- Create placeholders that later tasks fill: `ui/lesson/LessonDetailScreen.kt`, `ui/week/WeekScreen.kt`, `ui/travel/TravelScreen.kt`, `ui/settings/SettingsScreen.kt` (each a `ScreenScaffold` with `ScreenTitle` only, replaced in Tasks 8, 10, 11).

**Interfaces:**
- Produces:
  ```kotlin
  @Serializable object Today : NavKey
  @Serializable data class LessonDetail(val uid: String) : NavKey
  @Serializable object Week : NavKey
  @Serializable object Travel : NavKey
  @Serializable data class TrainDetail(val index: Int) : NavKey
  @Serializable object SettingsRoute : NavKey
  @Serializable object Link : NavKey
  ```

- [ ] **Step 1: Routes**

```kotlin
package nl.silkepilon.windesheim.ui.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable object Today : NavKey
@Serializable data class LessonDetail(val uid: String) : NavKey
@Serializable object Week : NavKey
@Serializable object Travel : NavKey
@Serializable data class TrainDetail(val index: Int) : NavKey
@Serializable object SettingsRoute : NavKey
@Serializable object Link : NavKey
```

- [ ] **Step 2: MainActivity with NavDisplay**

```kotlin
package nl.silkepilon.windesheim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSavedStateNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.rememberSceneSetupNavEntryDecorator
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import nl.silkepilon.windesheim.ui.lesson.LessonDetailScreen
import nl.silkepilon.windesheim.ui.nav.*
import nl.silkepilon.windesheim.ui.settings.LinkScreen
import nl.silkepilon.windesheim.ui.settings.SettingsScreen
import nl.silkepilon.windesheim.ui.theme.WindesheimTheme
import nl.silkepilon.windesheim.ui.today.TodayScreen
import nl.silkepilon.windesheim.ui.today.TodayViewModel
import nl.silkepilon.windesheim.ui.travel.TrainDetailScreen
import nl.silkepilon.windesheim.ui.travel.TravelScreen
import nl.silkepilon.windesheim.ui.travel.TravelViewModel
import nl.silkepilon.windesheim.ui.week.WeekScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as App).graph
        setContent {
            WindesheimTheme {
                AppScaffold {
                    val backStack = rememberNavBackStack(Today)
                    val todayVm: TodayViewModel = viewModel { TodayViewModel(graph.lessons, graph.settings.settings) }
                    NavDisplay(
                        backStack = backStack,
                        sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
                        entryDecorators = listOf(rememberSceneSetupNavEntryDecorator(), rememberSavedStateNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                        entryProvider = entryProvider {
                            entry<Today> {
                                TodayScreen(todayVm,
                                    onLesson = { backStack.add(LessonDetail(it.uid)) },
                                    onTravel = { backStack.add(Travel) },
                                    onWeek = { backStack.add(Week) },
                                    onSettings = { backStack.add(SettingsRoute) })
                            }
                            entry<LessonDetail> { key -> LessonDetailScreen(graph.lessons, key.uid, onBack = { backStack.removeLastOrNull() }) }
                            entry<Week> { WeekScreen(graph.lessons, onLesson = { backStack.add(LessonDetail(it.uid)) }, onBack = { backStack.removeLastOrNull() }) }
                            entry<Travel> {
                                val vm: TravelViewModel = viewModel { TravelViewModel(graph.travel, graph.lessons, graph.settings.settings, graph.location) }
                                TravelScreen(vm, onTrain = { backStack.add(TrainDetail(it)) })
                            }
                            entry<TrainDetail> { key ->
                                val vm: TravelViewModel = viewModel { TravelViewModel(graph.travel, graph.lessons, graph.settings.settings, graph.location) }
                                TrainDetailScreen(vm, key.index, onBack = { backStack.removeLastOrNull() })
                            }
                            entry<SettingsRoute> { SettingsScreen(graph.settings, onLink = { backStack.add(Link) }, onBack = { backStack.removeLastOrNull() }) }
                            entry<Link> { LinkScreen(graph.settings, graph.lessons, onDone = { backStack.removeAll { it != Today } }) }
                        },
                    )
                }
            }
        }
    }
}
```
Until Tasks 9–11 exist, `graph.travel`, `graph.location`, `TravelViewModel`, `TravelScreen`, `TrainDetailScreen`, `LinkScreen` are not defined: create the `entry<Travel>`, `entry<TrainDetail>` and `entry<Link>` blocks only in Task 10/11 and leave them out here. Placeholders in this task:

```kotlin
// ui/lesson/LessonDetailScreen.kt
@Composable fun LessonDetailScreen(repo: LessonRepository, uid: String, onBack: () -> Unit) { ScreenScaffold { ScreenTitle("Les") } }
// ui/week/WeekScreen.kt
@Composable fun WeekScreen(repo: LessonRepository, onLesson: (Lesson) -> Unit, onBack: () -> Unit) { ScreenScaffold { ScreenTitle("Week") } }
// ui/settings/SettingsScreen.kt
@Composable fun SettingsScreen(settings: SettingsStore, onLink: () -> Unit, onBack: () -> Unit) { ScreenScaffold { ScreenTitle("Instellingen") } }
```

- [ ] **Step 3: Build, install, verify** — tap "Deze week" → placeholder; swipe from left edge → back to Today; TimeText stays put during the transition (that is `AppScaffold` doing its job).

- [ ] **Step 4: Commit** — `feat: Navigation 3 back stack with swipe-to-dismiss`.

---

### Task 8: LessonDetailScreen + WeekScreen

Visual truth: `design/screenshots/06-week.png`, prototype pages `detail` and `week`.

**Files:**
- Replace: `ui/lesson/LessonDetailScreen.kt`, `ui/week/WeekScreen.kt`
- Create: `ui/components/InfoRow.kt`, `ui/components/DaySeparator.kt`

**Interfaces:**
- Consumes: `LessonRepository.lessons`, `TodayPlanner.week`, `Lesson.building/floor`, `toHm()`.
- Produces: `@Composable fun InfoRow(icon: ImageVector, label: String, value: String, modifier)`, `@Composable fun DaySeparator(day: String, meta: String, today: Boolean, modifier)`.

- [ ] **Step 1: InfoRow and DaySeparator**

```kotlin
// ui/components/InfoRow.kt
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

@Composable
fun InfoRow(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
        }
    }
}
```

```kotlin
// ui/components/DaySeparator.kt
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.HorizontalDivider
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

@Composable
fun DaySeparator(day: String, meta: String, today: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val accent = if (today) c.primary else c.secondaryDim
    Row(modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(accent, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(day, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (today) c.primary else c.onSurface)
        Spacer(Modifier.width(8.dp))
        HorizontalDivider(Modifier.weight(1f), color = c.outlineVariant)
        Spacer(Modifier.width(6.dp))
        Text(meta, style = MaterialTheme.typography.labelSmall, color = if (today) c.primary else c.onSurfaceVariant)
    }
}
```
If `HorizontalDivider` is not in `androidx.wear.compose.material3`, replace with `Box(Modifier.weight(1f).height(1.dp).background(c.outlineVariant))`.

- [ ] **Step 2: LessonDetailScreen**

```kotlin
package nl.silkepilon.windesheim.ui.lesson

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.ui.components.InfoRow
import nl.silkepilon.windesheim.ui.components.toHm

@Composable
fun LessonDetailScreen(repo: LessonRepository, uid: String, onBack: () -> Unit) {
    val lessons by repo.lessons.collectAsState()
    val lesson = lessons.firstOrNull { it.uid == uid }
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = state,
        edgeButton = { EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Medium, colors = ButtonDefaults.filledTonalButtonColors()) {
            Icon(Icons.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(6.dp)); Text("Terug") } },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            if (lesson == null) { item { Text("Les niet gevonden", Modifier.transformedHeight(this, spec)) }; return@TransformingLazyColumn }
            item {
                Column(Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                       horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${lesson.start.toHm()} – ${lesson.end.toHm()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(lesson.room.ifEmpty { "—" }, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(lesson.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
            item { InfoRow(Icons.Filled.Person, "Docent", lesson.teacher.ifEmpty { "—" }, Modifier.transformedHeight(this, spec)) }
            item { InfoRow(Icons.Filled.Groups, "Klas", lesson.classGroup, Modifier.transformedHeight(this, spec)) }
            item { InfoRow(Icons.Filled.School, "Onderwijseenheid", lesson.module.ifEmpty { "—" }, Modifier.transformedHeight(this, spec)) }
            if (lesson.building.isNotEmpty()) item {
                val floor = lesson.floor.let { if (it == "0") "begane grond" else "${it}e verdieping" }
                InfoRow(Icons.Filled.Apartment, "Gebouw", "${lesson.building} · $floor", Modifier.transformedHeight(this, spec))
            }
        }
    }
}
```

- [ ] **Step 3: WeekScreen**

```kotlin
package nl.silkepilon.windesheim.ui.week

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.ui.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun WeekScreen(repo: LessonRepository, onLesson: (Lesson) -> Unit, onBack: () -> Unit) {
    val lessons by repo.lessons.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val week = remember(lessons) { TodayPlanner.week(lessons, now) }
    val today = remember { LocalDate.now(TodayPlanner.defaultZone) }
    val nl = Locale("nl")
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = state,
        edgeButton = { EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Medium, colors = ButtonDefaults.filledTonalButtonColors()) {
            Icon(Icons.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(6.dp)); Text("Terug") } },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                val mon = week.first().date; val fri = week.last().date
                ScreenTitle("Week ${mon.format(DateTimeFormatter.ofPattern("w", nl))} · ${mon.dayOfMonth}–${fri.dayOfMonth} ${fri.format(DateTimeFormatter.ofPattern("MMM", nl))}",
                    Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding))
            }
            week.forEach { day ->
                item(key = "sep-${day.date}") {
                    val meta = when { day.date == today -> "${day.date.dayOfMonth} · vandaag"; day.lessons.isEmpty() -> "${day.date.dayOfMonth} · vrij"; else -> "${day.date.dayOfMonth} · ${day.lessons.size} ${if (day.lessons.size == 1) "les" else "lessen"}" }
                    DaySeparator(day.date.dayOfWeek.getDisplayName(TextStyle.FULL, nl).replaceFirstChar { it.titlecase() }, meta, day.date == today, Modifier.transformedHeight(this, spec))
                }
                if (day.lessons.isEmpty()) item(key = "free-${day.date}") {
                    Text(day.freeDayLabel ?: "Geen lessen", Modifier.fillMaxWidth().transformedHeight(this, spec).padding(bottom = 6.dp),
                         textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(day.lessons.size, key = { day.lessons[it].uid }) { i ->
                    val l = day.lessons[i]
                    val st = when { now >= l.end -> LessonCardState.Past; now >= l.start -> LessonCardState.Current; else -> LessonCardState.Upcoming }
                    LessonCard(l, st, null, SurfaceTransformation(spec),
                        Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)) { onLesson(l) }
                }
            }
        }
    }
}
```
Travel rows per day ("Vertrek thuis 07:12") are added in Task 10 once `TravelPlanner` exists; leave them out here.

- [ ] **Step 4: Build, install, screenshot Week and a lesson detail; compare with prototype.**

- [ ] **Step 5: Commit** — `feat: lesson detail and vertical week screens`.

---

### Task 9: NS API client, DTOs, walk time, TravelPlanner (TDD)

**Files:**
- Create: `data/ns/NsDto.kt`, `data/ns/NsClient.kt`, `data/ns/TravelRepository.kt`, `domain/travel/WalkTime.kt`, `domain/travel/TravelPlanner.kt`
- Create fixture: `wear/src/test/resources/ns-trips.json`
- Test: `domain/travel/WalkTimeTest.kt`, `domain/travel/TravelPlannerTest.kt`, `data/ns/NsClientTest.kt`
- Modify: `di/AppGraph.kt` (add `travel`, `location`)

**Interfaces:**
- Produces:
  ```kotlin
  object WalkTime { fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double
                    fun minutes(meters: Double): Int }                        // ceil(m*1.3 / 80 m/min)
  data class Trip(val legs: List<Leg>, val transfers: Int, val durationMin: Int, val cancelled: Boolean)
  data class Leg(val category: String /*IC, SPR, BUS*/, val direction: String, val fromName: String, val toName: String,
                 val plannedDep: Long, val actualDep: Long, val plannedArr: Long, val actualArr: Long,
                 val plannedTrack: String?, val actualTrack: String?) { val delayMin: Int get() = ((actualDep-plannedDep)/60000).toInt() }
  fun interface NsClient { suspend fun trips(from: String, to: String, dateTimeIso: String, searchForArrival: Boolean): List<Trip> }
  class KtorNsClient(http: HttpClient, apiKey: String) : NsClient
  class TravelRepository(client: NsClient, clock) { suspend fun trips(from, to, dateTimeMillis, searchForArrival): Result<List<Trip>> } // 2-min cache per (from,to,arrival)
  data class TravelAdvice(val direction: Direction, val walkMinutes: Int, val leaveAt: Long, val trips: List<Trip>, val chosen: Trip?)
  enum class Direction { ToSchool, ToHome }
  object TravelPlanner {
      fun toHome(lastLessonEnd: Long, campusWalkMinutes: Int, trips: List<Trip>, now: Long): TravelAdvice
      fun toSchool(firstLessonStart: Long, campusWalkMinutes: Int, homeWalkMinutes: Int, trips: List<Trip>, now: Long, marginMinutes: Int = 5): TravelAdvice }
  ```

- [ ] **Step 1: NS fixture** — `wear/src/test/resources/ns-trips.json` (shape of Reisinformatie API v3 `/trips`; fields beyond these are ignored):

```json
{
  "trips": [
    {
      "plannedDurationInMinutes": 57, "transfers": 0, "status": "NORMAL",
      "legs": [
        {
          "cancelled": false, "direction": "Amsterdam Centraal",
          "product": { "categoryCode": "IC", "displayName": "NS Intercity", "number": "1642" },
          "origin":      { "name": "Zwolle",             "plannedDateTime": "2026-09-23T16:41:00+0200", "actualDateTime": "2026-09-23T16:43:00+0200", "plannedTrack": "5", "actualTrack": "5" },
          "destination": { "name": "Amersfoort Centraal", "plannedDateTime": "2026-09-23T17:38:00+0200", "actualDateTime": "2026-09-23T17:40:00+0200", "plannedTrack": "3" }
        }
      ]
    },
    {
      "plannedDurationInMinutes": 71, "transfers": 1, "status": "NORMAL",
      "legs": [
        {
          "cancelled": false, "direction": "Utrecht Centraal",
          "product": { "categoryCode": "SPR", "displayName": "NS Sprinter", "number": "5646" },
          "origin":      { "name": "Zwolle",  "plannedDateTime": "2026-09-23T16:56:00+0200", "actualDateTime": "2026-09-23T16:56:00+0200", "plannedTrack": "6" },
          "destination": { "name": "Amersfoort Centraal", "plannedDateTime": "2026-09-23T18:07:00+0200", "actualDateTime": "2026-09-23T18:07:00+0200" }
        }
      ]
    },
    {
      "plannedDurationInMinutes": 57, "transfers": 0, "status": "CANCELLED",
      "legs": [
        {
          "cancelled": true, "direction": "Amsterdam Centraal",
          "product": { "categoryCode": "IC", "displayName": "NS Intercity", "number": "1644" },
          "origin":      { "name": "Zwolle", "plannedDateTime": "2026-09-23T17:11:00+0200", "plannedTrack": "5" },
          "destination": { "name": "Amersfoort Centraal", "plannedDateTime": "2026-09-23T18:08:00+0200" }
        }
      ]
    }
  ]
}
```

- [ ] **Step 2: Failing tests**

`WalkTimeTest.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.travel

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WalkTimeTest {
    @Test fun `campus to Zwolle station is about 700 m and 12 min by formula`() {
        val m = WalkTime.haversineMeters(52.4995, 6.0840, 52.5048, 6.0916)   // Windesheim campus -> Zwolle station
        assertThat(m).isWithin(120.0).of(780.0)
        assertThat(WalkTime.minutes(700.0)).isEqualTo(12)   // ceil(700*1.3/80)
    }
    @Test fun `zero distance is zero minutes`() { assertThat(WalkTime.minutes(0.0)).isEqualTo(0) }
}
```

`TravelPlannerTest.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.travel

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TravelPlannerTest {
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()
    private fun leg(dep: String, arr: String, cat: String = "IC", delay: Int = 0, cancelled: Boolean = false) = Leg(
        category = cat, direction = "Amsterdam Centraal", fromName = "Zwolle", toName = "Amersfoort Centraal",
        plannedDep = at(dep), actualDep = at(dep) + delay * 60_000L, plannedArr = at(arr), actualArr = at(arr) + delay * 60_000L,
        plannedTrack = "5", actualTrack = "5")
    private val trips = listOf(
        Trip(listOf(leg("2026-09-23T16:25", "2026-09-23T17:22")), 0, 57, false),            // too early (walk 9 min from 16:30)
        Trip(listOf(leg("2026-09-23T16:41", "2026-09-23T17:38", delay = 2)), 0, 57, false),
        Trip(listOf(leg("2026-09-23T16:56", "2026-09-23T18:07", cat = "SPR")), 1, 71, false),
        Trip(listOf(leg("2026-09-23T17:11", "2026-09-23T18:08", cancelled = true)), 0, 57, true),
    )

    @Test fun `to home picks first trip reachable after last lesson plus walk and skips cancelled`() {
        val a = TravelPlanner.toHome(lastLessonEnd = at("2026-09-23T16:30"), campusWalkMinutes = 9, trips = trips, now = at("2026-09-23T16:20"))
        assertThat(a.direction).isEqualTo(Direction.ToHome)
        assertThat(a.chosen?.legs?.first()?.plannedDep).isEqualTo(at("2026-09-23T16:41"))
        assertThat(a.trips.map { it.legs.first().plannedDep }).containsExactly(at("2026-09-23T16:41"), at("2026-09-23T16:56")).inOrder()
        assertThat(a.leaveAt).isEqualTo(at("2026-09-23T16:34"))   // actual 16:43 minus 9 min walk
        assertThat(a.walkMinutes).isEqualTo(9)
    }

    @Test fun `to school picks latest arrival that still makes the first lesson with margin`() {
        val morning = listOf(
            Trip(listOf(leg("2026-09-23T09:33", "2026-09-23T10:28")), 0, 55, false),   // arrives 10:28 + 9 walk + 5 margin = 10:42 > 10:30 -> too late
            Trip(listOf(leg("2026-09-23T09:03", "2026-09-23T09:58")), 0, 55, false),
            Trip(listOf(leg("2026-09-23T08:33", "2026-09-23T09:28")), 0, 55, false),
        )
        val a = TravelPlanner.toSchool(firstLessonStart = at("2026-09-23T10:30"), campusWalkMinutes = 9, homeWalkMinutes = 10, trips = morning, now = at("2026-09-23T07:00"))
        assertThat(a.chosen?.legs?.first()?.plannedDep).isEqualTo(at("2026-09-23T09:03"))
        assertThat(a.leaveAt).isEqualTo(at("2026-09-23T08:53"))   // 09:03 minus 10 min walk from home
        assertThat(a.walkMinutes).isEqualTo(10)
    }

    @Test fun `no reachable trip gives null chosen`() {
        val a = TravelPlanner.toHome(at("2026-09-23T18:00"), 9, trips, at("2026-09-23T18:00"))
        assertThat(a.chosen).isNull(); assertThat(a.trips).isEmpty()
    }
}
```

`NsClientTest.kt` (Ktor MockEngine):
```kotlin
package nl.silkepilon.windesheim.data.ns

import com.google.common.truth.Truth.assertThat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test

class NsClientTest {
    private val body = javaClass.getResource("/ns-trips.json")!!.readText()

    @Test fun `maps v3 trips and sends subscription header`() = runTest {
        var seen: io.ktor.client.request.HttpRequestData? = null
        val engine = MockEngine { req -> seen = req; respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
        val http = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
        val trips = KtorNsClient(http, "secret").trips("ZL", "AMF", "2026-09-23T16:39:00+02:00", searchForArrival = false)
        assertThat(seen!!.headers["Ocp-Apim-Subscription-Key"]).isEqualTo("secret")
        assertThat(seen!!.url.parameters["fromStation"]).isEqualTo("ZL")
        assertThat(trips).hasSize(3)
        val ic = trips[0].legs[0]
        assertThat(ic.category).isEqualTo("IC"); assertThat(ic.delayMin).isEqualTo(2); assertThat(ic.actualTrack).isEqualTo("5")
        assertThat(trips[2].cancelled).isTrue()
    }
}
```

- [ ] **Step 3: Run → unresolved references.**

- [ ] **Step 4: Implement**

`domain/travel/WalkTime.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.travel

import kotlin.math.*

object WalkTime {
    private const val EARTH_M = 6_371_000.0
    private const val STREET_FACTOR = 1.3
    private const val METERS_PER_MIN = 80.0   // 4.8 km/h

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1); val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_M * asin(sqrt(a))
    }
    fun minutes(meters: Double): Int = ceil(meters * STREET_FACTOR / METERS_PER_MIN).toInt()
}
```

`domain/travel/TravelPlanner.kt`:
```kotlin
package nl.silkepilon.windesheim.domain.travel

data class Leg(
    val category: String, val direction: String, val fromName: String, val toName: String,
    val plannedDep: Long, val actualDep: Long, val plannedArr: Long, val actualArr: Long,
    val plannedTrack: String?, val actualTrack: String?,
) { val delayMin: Int get() = ((actualDep - plannedDep) / 60_000L).toInt() }

data class Trip(val legs: List<Leg>, val transfers: Int, val durationMin: Int, val cancelled: Boolean) {
    val dep: Long get() = legs.first().actualDep
    val arr: Long get() = legs.last().actualArr
}

enum class Direction { ToSchool, ToHome }

data class TravelAdvice(val direction: Direction, val walkMinutes: Int, val leaveAt: Long, val trips: List<Trip>, val chosen: Trip?)

object TravelPlanner {
    private const val MIN = 60_000L

    fun toHome(lastLessonEnd: Long, campusWalkMinutes: Int, trips: List<Trip>, now: Long): TravelAdvice {
        val earliest = maxOf(lastLessonEnd, now) + campusWalkMinutes * MIN
        val ok = trips.filter { !it.cancelled && it.dep >= earliest }.sortedBy { it.dep }
        val chosen = ok.firstOrNull()
        return TravelAdvice(Direction.ToHome, campusWalkMinutes, (chosen?.dep ?: earliest) - campusWalkMinutes * MIN, ok, chosen)
    }

    fun toSchool(firstLessonStart: Long, campusWalkMinutes: Int, homeWalkMinutes: Int, trips: List<Trip>, now: Long, marginMinutes: Int = 5): TravelAdvice {
        val latestArrival = firstLessonStart - (campusWalkMinutes + marginMinutes) * MIN
        val ok = trips.filter { !it.cancelled && it.arr <= latestArrival && it.dep >= now }.sortedByDescending { it.arr }
        val chosen = ok.firstOrNull()
        return TravelAdvice(Direction.ToSchool, homeWalkMinutes, (chosen?.dep ?: latestArrival) - homeWalkMinutes * MIN, ok, chosen)
    }
}
```

`data/ns/NsDto.kt`:
```kotlin
package nl.silkepilon.windesheim.data.ns

import kotlinx.serialization.Serializable
import nl.silkepilon.windesheim.domain.travel.Leg
import nl.silkepilon.windesheim.domain.travel.Trip
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Serializable data class TripsResponse(val trips: List<TripDto> = emptyList())
@Serializable data class TripDto(val plannedDurationInMinutes: Int = 0, val transfers: Int = 0, val status: String = "NORMAL", val legs: List<LegDto> = emptyList())
@Serializable data class LegDto(val cancelled: Boolean = false, val direction: String = "", val product: ProductDto = ProductDto(), val origin: StopDto, val destination: StopDto)
@Serializable data class ProductDto(val categoryCode: String = "", val displayName: String = "", val number: String = "")
@Serializable data class StopDto(val name: String = "", val plannedDateTime: String, val actualDateTime: String? = null, val plannedTrack: String? = null, val actualTrack: String? = null)

private val nsFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ")
internal fun nsMillis(s: String): Long = OffsetDateTime.parse(s, nsFmt).toInstant().toEpochMilli()

fun TripDto.toDomain(): Trip = Trip(
    legs = legs.map { l -> Leg(
        category = l.product.categoryCode, direction = l.direction, fromName = l.origin.name, toName = l.destination.name,
        plannedDep = nsMillis(l.origin.plannedDateTime), actualDep = nsMillis(l.origin.actualDateTime ?: l.origin.plannedDateTime),
        plannedArr = nsMillis(l.destination.plannedDateTime), actualArr = nsMillis(l.destination.actualDateTime ?: l.destination.plannedDateTime),
        plannedTrack = l.origin.plannedTrack, actualTrack = l.origin.actualTrack ?: l.origin.plannedTrack) },
    transfers = transfers, durationMin = plannedDurationInMinutes,
    cancelled = status == "CANCELLED" || legs.any { it.cancelled },
)
```

`data/ns/NsClient.kt`:
```kotlin
package nl.silkepilon.windesheim.data.ns

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import nl.silkepilon.windesheim.domain.travel.Trip

fun interface NsClient { suspend fun trips(from: String, to: String, dateTimeIso: String, searchForArrival: Boolean): List<Trip> }

class KtorNsClient(private val http: HttpClient, private val apiKey: String) : NsClient {
    override suspend fun trips(from: String, to: String, dateTimeIso: String, searchForArrival: Boolean): List<Trip> =
        http.get("https://gateway.apiportal.ns.nl/reisinformatie-api/api/v3/trips") {
            header("Ocp-Apim-Subscription-Key", apiKey)
            url.parameters.append("fromStation", from)
            url.parameters.append("toStation", to)
            url.parameters.append("dateTime", dateTimeIso)
            url.parameters.append("searchForArrival", searchForArrival.toString())
        }.body<TripsResponse>().trips.map { it.toDomain() }
}
```

`data/ns/TravelRepository.kt`:
```kotlin
package nl.silkepilon.windesheim.data.ns

import nl.silkepilon.windesheim.domain.travel.Trip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TravelRepository(private val client: NsClient, private val clock: () -> Long = System::currentTimeMillis) {
    private data class Key(val from: String, val to: String, val minute: Long, val arrival: Boolean)
    private var cache: Pair<Key, Pair<Long, List<Trip>>>? = null
    private val iso = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

    suspend fun trips(from: String, to: String, dateTimeMillis: Long, searchForArrival: Boolean): Result<List<Trip>> {
        val key = Key(from, to, dateTimeMillis / 60_000L, searchForArrival)
        cache?.let { (k, v) -> if (k == key && clock() - v.first < 2 * 60_000L) return Result.success(v.second) }
        return runCatching {
            client.trips(from, to, Instant.ofEpochMilli(dateTimeMillis).atZone(ZoneId.of("Europe/Amsterdam")).format(iso), searchForArrival)
        }.onSuccess { cache = key to (clock() to it) }
    }
}
```

`di/AppGraph.kt` — add:
```kotlin
val travel = TravelRepository(KtorNsClient(http, BuildConfig.NS_API_KEY))
val location: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context)
```
(imports `com.google.android.gms.location.FusedLocationProviderClient`, `com.google.android.gms.location.LocationServices`, `nl.silkepilon.windesheim.BuildConfig`.)

- [ ] **Step 5: Run all unit tests → all PASS. Build → success.**

- [ ] **Step 6: Commit** — `feat: NS trips client, walk time and travel planner`.

---

### Task 10: TravelViewModel, TravelScreen, TrainDetailScreen

Visual truth: `design/screenshots/04-travel.png`, prototype pages `travel` and `trainDetail`.

**Files:**
- Create: `ui/travel/TravelViewModel.kt`, `ui/travel/TravelScreen.kt`, `ui/travel/TrainDetailScreen.kt`, `ui/components/TravelLegCard.kt`
- Modify: `MainActivity.kt` (add `entry<Travel>` and `entry<TrainDetail>` exactly as written in Task 7 Step 2), `ui/week/WeekScreen.kt` (add travel rows), `AndroidManifest.xml` (already has location permissions)
- Test: `ui/travel/TravelViewModelTest.kt`

**Interfaces:**
- Consumes: `TravelRepository`, `LessonRepository`, `Flow<Settings>`, `TodayPlanner`, `TravelPlanner`, `WalkTime`.
- Produces:
  ```kotlin
  data class TravelUi(val loading: Boolean, val advice: TravelAdvice?, val minutesUntilLeave: Int?, val error: String?, val title: String, val updatedAt: Long?)
  class TravelViewModel(travel: TravelRepository, lessons: LessonRepository, settingsFlow: Flow<Settings>,
                        location: FusedLocationProviderClient?, clock: () -> Long = System::currentTimeMillis) : ViewModel() {
      val ui: StateFlow<TravelUi>; fun refresh() }
  ```

- [ ] **Step 1: Failing ViewModel test**

```kotlin
package nl.silkepilon.windesheim.ui.travel

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.ns.TravelRepository
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.domain.travel.Leg
import nl.silkepilon.windesheim.domain.travel.Trip
import org.junit.*
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TravelViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()
    @Before fun setMain() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun resetMain() { Dispatchers.resetMain() }

    private fun trip(dep: String, arr: String) = Trip(listOf(Leg("IC", "Amsterdam Centraal", "Zwolle", "Amersfoort Centraal",
        at(dep), at(dep), at(arr), at(arr), "5", "5")), 0, 57, false)

    @Test fun `afternoon on a school day plans trip home from last lesson`() = runTest {
        val now = at("2026-09-23T16:20")
        val lessons = LessonRepository({ ics }, tmp.newFile(), clock = { now }).also { it.refresh("k") }
        val travel = TravelRepository({ _, _, _, _ -> listOf(trip("2026-09-23T16:41", "2026-09-23T17:38")) }, clock = { now })
        val vm = TravelViewModel(travel, lessons, flowOf(Settings(icalKey = "k")), location = null, clock = { now })
        vm.refresh()
        val ui = vm.ui.value
        assertThat(ui.title).isEqualTo("Naar huis")
        assertThat(ui.advice?.chosen?.dep).isEqualTo(at("2026-09-23T16:41"))
        assertThat(ui.minutesUntilLeave).isEqualTo(12)    // leave 16:32, now 16:20
    }

    @Test fun `morning before first lesson plans trip to school`() = runTest {
        val now = at("2026-09-23T07:00")
        val lessons = LessonRepository({ ics }, tmp.newFile(), clock = { now }).also { it.refresh("k") }
        val travel = TravelRepository({ _, _, _, _ -> listOf(trip("2026-09-23T09:03", "2026-09-23T09:58")) }, clock = { now })
        val vm = TravelViewModel(travel, lessons, flowOf(Settings(icalKey = "k")), null, clock = { now })
        vm.refresh()
        assertThat(vm.ui.value.title).isEqualTo("Naar school")
        assertThat(vm.ui.value.minutesUntilLeave).isEqualTo(113)   // leave 08:53
    }
}
```

- [ ] **Step 2: Run → unresolved.**

- [ ] **Step 3: Implement ViewModel**

```kotlin
package nl.silkepilon.windesheim.ui.travel

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.ns.TravelRepository
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.domain.travel.*
import kotlin.coroutines.resume

data class TravelUi(val loading: Boolean = true, val advice: TravelAdvice? = null, val minutesUntilLeave: Int? = null, val error: String? = null, val title: String = "Reis", val updatedAt: Long? = null)

class TravelViewModel(
    private val travel: TravelRepository,
    private val lessons: LessonRepository,
    settingsFlow: Flow<Settings>,
    private val location: FusedLocationProviderClient?,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val settings = settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    private val _ui = MutableStateFlow(TravelUi())
    val ui: StateFlow<TravelUi> = _ui

    init { viewModelScope.launch { lessons.loadCache(); refresh() } }

    fun refresh() = viewModelScope.launch {
        val s = settings.value
        val now = clock()
        val today = TodayPlanner.plan(lessons.lessons.value, now)
        val first = today.first; val last = today.last
        if (first == null || last == null) { _ui.value = TravelUi(false, null, null, "Geen lessen vandaag", "Reis", now); return@launch }
        _ui.value = _ui.value.copy(loading = true)
        val toSchool = now < first.start - 30 * 60_000L
        val result = if (toSchool) {
            val homeWalk = walkFromCurrentLocation() ?: s.homeWalkMinutes
            travel.trips(s.homeStation, s.schoolStation, first.start - s.campusWalkMinutes * 60_000L, searchForArrival = true)
                .map { TravelPlanner.toSchool(first.start, s.campusWalkMinutes, homeWalk, it, now) }
        } else {
            travel.trips(s.schoolStation, s.homeStation, maxOf(now, last.end) + s.campusWalkMinutes * 60_000L, searchForArrival = false)
                .map { TravelPlanner.toHome(last.end, s.campusWalkMinutes, it, now) }
        }
        _ui.value = result.fold(
            onSuccess = { a -> TravelUi(false, a, ((a.leaveAt - now) / 60_000L).toInt().coerceAtLeast(0), null, if (toSchool) "Naar school" else "Naar huis", updatedAt = now) },
            onFailure = { e -> _ui.value.copy(loading = false, error = "Reisadvies niet beschikbaar", title = if (toSchool) "Naar school" else "Naar huis") },
        )
    }

    /** Walk minutes from the watch's last known location to the home station; null when no fix/permission. */
    @SuppressLint("MissingPermission")
    private suspend fun walkFromCurrentLocation(): Int? {
        val client = location ?: return null
        val s = settings.value
        val (lat, lon) = STATION_COORDS[s.homeStation] ?: return null
        return runCatching {
            suspendCancellableCoroutine<Int?> { cont ->
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { loc -> cont.resume(loc?.let { WalkTime.minutes(WalkTime.haversineMeters(it.latitude, it.longitude, lat, lon)) }) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }.getOrNull()
    }

    companion object {
        val STATION_COORDS = mapOf("ZL" to (52.5048 to 6.0916), "AMF" to (52.1538 to 5.3737), "UT" to (52.0894 to 5.1100), "ASD" to (52.3789 to 4.9003), "DV" to (52.2574 to 6.1606))
    }
}
```

- [ ] **Step 4: Run tests → 2 PASS.**

- [ ] **Step 5: TravelLegCard + TravelScreen + TrainDetailScreen**

`ui/components/TravelLegCard.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.*
import nl.silkepilon.windesheim.domain.travel.Trip

@Composable
fun WalkLegCard(minutes: Int, from: String, to: String, arriveAt: String, transformation: SurfaceTransformation, modifier: Modifier = Modifier) {
    Card(onClick = {}, enabled = false, transformation = transformation, modifier = modifier.fillMaxWidth(),
         colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DirectionsWalk, null, tint = MaterialTheme.colorScheme.secondary); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text("Loop $minutes min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold); Text("$from → $to", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(arriveAt, style = MaterialTheme.typography.numeralSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TripCard(trip: Trip, highlighted: Boolean, transformation: SurfaceTransformation, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val leg = trip.legs.first()
    val colors = if (highlighted) CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer) else CardDefaults.cardColors()
    Card(onClick = onClick, colors = colors, transformation = transformation, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(if (leg.category == "BUS") c.tertiary else c.primary, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text(leg.category, color = if (leg.category == "BUS") c.onTertiary else c.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(leg.plannedDep.toHm(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (leg.delayMin > 0) Text(" +${leg.delayMin}", color = c.error, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                val track = leg.actualTrack?.let { " · spoor $it" } ?: ""
                val tr = if (trip.transfers > 0) " · ${trip.transfers} overstap" else ""
                Text("${leg.fromName} → ${trip.legs.last().toName}$track$tr", style = MaterialTheme.typography.labelMedium, maxLines = 1, color = LocalContentColor.current.copy(alpha = .75f))
            }
            Icon(Icons.Filled.KeyboardArrowRight, null)
        }
    }
}
```

`ui/travel/TravelScreen.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.travel

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Train
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.domain.travel.Direction
import nl.silkepilon.windesheim.ui.components.*

@Composable
fun TravelScreen(vm: TravelViewModel, onTrain: (Int) -> Unit) {
    val ui by vm.ui.collectAsState()
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    // No refresh EdgeButton: advice refreshes on open and every 60 s while visible (Wear M3 has no pull-to-refresh).
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); vm.refresh() } }
    ScreenScaffold(scrollState = state) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item { ScreenTitle(ui.title, Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)) }
            val a = ui.advice
            when {
                ui.error != null && a == null -> item { Text(ui.error!!, Modifier.transformedHeight(this, spec)) }
                a == null -> item { Text("Reisadvies laden…", Modifier.transformedHeight(this, spec)) }
                else -> {
                    val chosen = a.chosen
                    item {
                        val footer = if (chosen != null) "Loop ${a.leaveAt.toHm()} · trein ${chosen.legs.first().plannedDep.toHm()} · aankomst ${chosen.arr.toHm()}" else "Geen trein gevonden"
                        HeroCard("Vertrek over", "${ui.minutesUntilLeave ?: 0}", "min", footer,
                            progress = chosen?.let { 1f - ((ui.minutesUntilLeave ?: 0) / 60f).coerceIn(0f, 1f) }, icon = Icons.Filled.Train,
                            modifier = Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding))
                    }
                    item { ListHeader(transformation = SurfaceTransformation(spec), modifier = Modifier.transformedHeight(this, spec)) { Text("Route") } }
                    item {
                        val (from, to) = if (a.direction == Direction.ToHome) "Campus" to "Zwolle" else "Thuis" to "Station"
                        WalkLegCard(a.walkMinutes, from, to, (a.leaveAt + a.walkMinutes * 60_000L).toHm(), SurfaceTransformation(spec),
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding))
                    }
                    items(a.trips.size.coerceAtMost(4)) { i ->
                        if (i == 1) ListHeader(transformation = SurfaceTransformation(spec), modifier = Modifier.transformedHeight(this, spec)) { Text("Later") }
                        TripCard(a.trips[i], highlighted = i == 0, SurfaceTransformation(spec),
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)) { onTrain(i) }
                    }
                    item {
                        TextButton(onClick = { vm.refresh() }, modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)) {
                            Text("Bijgewerkt ${ui.updatedAt?.toHm() ?: "—"} · automatisch elke minuut", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
```
(`items(count)` with a header inside the same item is a simplification; if `ListHeader` inside an item breaks the layout, emit the "Later" header as its own `item` before `items(...)` for indices ≥ 1.)

`ui/travel/TrainDetailScreen.kt`:
```kotlin
package nl.silkepilon.windesheim.ui.travel

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.ui.components.InfoRow
import nl.silkepilon.windesheim.ui.components.toHm

@Composable
fun TrainDetailScreen(vm: TravelViewModel, index: Int, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val trip = ui.advice?.trips?.getOrNull(index)
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = state,
        edgeButton = { EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Medium, colors = ButtonDefaults.filledTonalButtonColors()) {
            Icon(Icons.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(6.dp)); Text("Terug") } },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            if (trip == null) { item { Text("Reis niet gevonden", Modifier.transformedHeight(this, spec)) }; return@TransformingLazyColumn }
            val leg = trip.legs.first(); val c = MaterialTheme.colorScheme
            item {
                Column(Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${if (leg.category == "IC") "Intercity" else if (leg.category == "SPR") "Sprinter" else leg.category} · ${leg.fromName}", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(leg.actualDep.toHm(), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                    if (leg.delayMin > 0) Text("+${leg.delayMin} min · gepland ${leg.plannedDep.toHm()}", color = c.error, style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                Card(onClick = {}, enabled = false, transformation = SurfaceTransformation(spec), colors = CardDefaults.cardColors(containerColor = c.surfaceContainerLow),
                     modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Spoor", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        Text(leg.actualTrack ?: "?", style = MaterialTheme.typography.numeralExtraLarge, fontWeight = FontWeight.Bold, color = c.primary)
                    }
                }
            }
            item { InfoRow(Icons.Filled.Flag, "Richting", leg.direction, Modifier.transformedHeight(this, spec)) }
            item { InfoRow(Icons.Filled.LocationOn, "Aankomst", "${trip.arr.toHm()} · ${trip.legs.last().toName}", Modifier.transformedHeight(this, spec)) }
            item {
                val a = ui.advice!!
                val margin = ((trip.dep - a.leaveAt) / 60_000L - a.walkMinutes).toInt()
                InfoRow(Icons.Filled.DirectionsWalk, "Nu vertrekken?", if ((ui.minutesUntilLeave ?: 0) <= 0) "Ja, ${a.walkMinutes} min lopen, $margin min marge" else "Over ${ui.minutesUntilLeave} min", Modifier.transformedHeight(this, spec))
            }
        }
    }
}
```

- [ ] **Step 6: Wire `entry<Travel>` and `entry<TrainDetail>` into `MainActivity` (code in Task 7 Step 2). Request location permission on first open of Travel:** in `TravelScreen` add
```kotlin
val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }
LaunchedEffect(Unit) { launcher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }
```
(imports `androidx.activity.compose.rememberLauncherForActivityResult`, `androidx.activity.result.contract.ActivityResultContracts`.)

- [ ] **Step 7: WeekScreen travel rows** — in `WeekScreen`, after each day's `DaySeparator` and before its lessons, add for days with lessons:
```kotlin
item(key = "travel-${day.date}") {
    Row(Modifier.fillMaxWidth().transformedHeight(this, spec).padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Train, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp))
        Text("Eerste les ${day.first!!.start.toHm()} · laatste ${day.last!!.end.toHm()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
    }
}
```
(Real train times per day would need one NS call per day; out of scope. Times shown are lesson boundaries.)

- [ ] **Step 8: Build, install with `NS_API_KEY` filled, open Travel on the emulator at a time with lessons (set emulator clock: `adb shell date 092316202026.00` after `adb root`), screenshot, compare with `design/screenshots/04-travel.png`.**

- [ ] **Step 9: Commit** — `feat: travel advice screens with NS trips and walking time`.

---

### Task 11: Settings + "Rooster koppelen" (RemoteInput key entry, OpenOnPhone, confirmation)

Visual truth: prototype pages `settings`, `link`, `keyInput`, `phone`, `done`.

**Files:**
- Replace: `ui/settings/SettingsScreen.kt`
- Create: `ui/settings/LinkScreen.kt`, `ui/settings/KeyInputLauncher.kt`
- Modify: `MainActivity.kt` (add `entry<Link>` from Task 7), `App.kt` (**remove the debug key seeding from Task 6 Step 7**)
- Test: `ui/settings/KeyValidationTest.kt`

**Interfaces:**
- Produces: `object KeyValidation { fun extractKey(input: String): String? }` — accepts a bare GUID or a full iCal URL, returns lowercase GUID or null.

- [ ] **Step 1: Failing test**

```kotlin
package nl.silkepilon.windesheim.ui.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class KeyValidationTest {
    @Test fun `accepts bare guid`() { assertThat(KeyValidation.extractKey(" 6015C61D-105f-48ca-aabc-d160903aa30e ")).isEqualTo("6015c61d-105f-48ca-aabc-d160903aa30e") }
    @Test fun `accepts full url`() { assertThat(KeyValidation.extractKey("https://ical.windesheim.nl/api/Rooster-v10?culture=en&key=6015c61d-105f-48ca-aabc-d160903aa30e")).isEqualTo("6015c61d-105f-48ca-aabc-d160903aa30e") }
    @Test fun `rejects garbage`() { assertThat(KeyValidation.extractKey("hello")).isNull() }
}
```

- [ ] **Step 2: Implement `KeyValidation` (in `KeyInputLauncher.kt`)**

```kotlin
package nl.silkepilon.windesheim.ui.settings

import android.app.RemoteInput
import android.content.Intent
import androidx.wear.input.RemoteInputIntentHelper

object KeyValidation {
    private val guid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    fun extractKey(input: String): String? = guid.find(input)?.value?.lowercase()
}

object KeyInputLauncher {
    const val RESULT_KEY = "ical_key"
    fun intent(): Intent {
        val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
        val ri = RemoteInput.Builder(RESULT_KEY).setLabel("Sleutel (na key=)").setAllowFreeFormInput(true).build()
        RemoteInputIntentHelper.putRemoteInputsExtra(intent, listOf(ri))
        return intent
    }
    fun result(data: Intent?): String? = data?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(RESULT_KEY)?.toString() }
}
```

- [ ] **Step 3: LinkScreen**

```kotlin
package nl.silkepilon.windesheim.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import kotlinx.coroutines.launch
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.SettingsStore

@Composable
fun LinkScreen(settings: SettingsStore, lessons: LessonRepository, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var successCount by remember { mutableStateOf<Int?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var showPhone by remember { mutableStateOf(false) }

    fun tryKey(raw: String?) {
        val key = raw?.let(KeyValidation::extractKey)
        if (key == null) { failure = "Sleutel niet herkend"; return }
        scope.launch {
            busy = true
            lessons.refresh(key, force = true).fold(
                onSuccess = { n -> settings.update { it.copy(icalKey = key) }; successCount = n },
                onFailure = { failure = "Sleutel niet herkend" })
            busy = false
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tryKey(KeyInputLauncher.result(it.data)) }

    val state = rememberTransformingLazyColumnState(); val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = state) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                Column(Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Text("Rooster koppelen", style = MaterialTheme.typography.titleMedium)
                    Text("Plak de sleutel uit je ical-link (deel na key=)", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Button(onClick = { launcher.launch(KeyInputLauncher.intent()) }, enabled = !busy, transformation = SurfaceTransformation(spec),
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    icon = { Icon(Icons.Filled.Keyboard, null) }, secondaryLabel = { Text("of dicteren") }) { Text("Sleutel typen") }
            }
            item {
                Button(onClick = { showPhone = true }, colors = ButtonDefaults.filledTonalButtonColors(), transformation = SurfaceTransformation(spec),
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    icon = { Icon(Icons.Filled.PhoneAndroid, null) }, secondaryLabel = { Text("fase 2") }) { Text("Via telefoon") }
            }
        }
    }
    SuccessConfirmationDialog(visible = successCount != null, onDismissRequest = onDone,
        curvedText = { successCount?.let { confirmationDialogCurvedText("$it lessen geladen") } })
    FailureConfirmationDialog(visible = failure != null, onDismissRequest = { failure = null },
        curvedText = { confirmationDialogCurvedText(failure ?: "") })
    OpenOnPhoneDialog(visible = showPhone, onDismissRequest = { showPhone = false })
}
```
`OpenOnPhoneDialog` here is UI-only (phase 2 wires the companion via `wear-remote-interactions`); the dialog auto-dismisses.

- [ ] **Step 4: SettingsScreen**

```kotlin
package nl.silkepilon.windesheim.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import kotlinx.coroutines.launch
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.data.settings.SettingsStore
import nl.silkepilon.windesheim.ui.components.ScreenTitle

private val STATIONS = listOf("AMF" to "Amersfoort Centraal", "UT" to "Utrecht Centraal", "ASD" to "Amsterdam Centraal", "DV" to "Deventer", "ZL" to "Zwolle")

@Composable
fun SettingsScreen(settings: SettingsStore, onLink: () -> Unit, onBack: () -> Unit) {
    val s by settings.settings.collectAsState(initial = Settings())
    val scope = rememberCoroutineScope()
    fun update(block: (Settings) -> Settings) = scope.launch { settings.update(block) }
    val state = rememberTransformingLazyColumnState(); val spec = rememberTransformationSpec()
    val itemMod: androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope.() -> Modifier = {
        Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding)
    }
    ScreenScaffold(scrollState = state,
        edgeButton = { EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Medium, colors = ButtonDefaults.filledTonalButtonColors()) {
            Icon(Icons.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(6.dp)); Text("Terug") } },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item { ScreenTitle("Instellingen", Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)) }
            item {
                Button(onClick = onLink, modifier = itemMod(), transformation = SurfaceTransformation(spec), icon = { Icon(Icons.Filled.Link, null) },
                    secondaryLabel = { Text(if (s.icalKey.isBlank()) "Niet gekoppeld" else "ical.windesheim.nl · ${s.icalKey.take(4)}…${s.icalKey.takeLast(3)}") }) { Text("Rooster koppelen") }
            }
            item {
                val next = STATIONS[(STATIONS.indexOfFirst { it.first == s.homeStation } + 1) % STATIONS.size]
                Button(onClick = { update { it.copy(homeStation = next.first, homeStationName = next.second) } }, modifier = itemMod(), transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(), icon = { Icon(Icons.Filled.Home, null) }, secondaryLabel = { Text(s.homeStationName) }) { Text("Thuisstation") }
            }
            item {
                Stepper(value = s.campusWalkMinutes, onValueChange = { v -> update { it.copy(campusWalkMinutes = v) } }, valueProgression = 3..25, decreaseIcon = { Icon(Icons.Filled.Remove, null) }, increaseIcon = { Icon(Icons.Filled.Add, null) },
                    modifier = Modifier.fillMaxWidth().height(120.dp).transformedHeight(this, spec)) { Text("Loop campus → Zwolle: ${s.campusWalkMinutes} min") }
            }
            item {
                SwitchButton(checked = s.notifyDeparture, onCheckedChange = { v -> update { it.copy(notifyDeparture = v) } }, modifier = itemMod(), transformation = SurfaceTransformation(spec),
                    icon = { Icon(Icons.Filled.Notifications, null) }, secondaryLabel = { Text("10 min voor vertrek") }) { Text("Vertrekmelding") }
            }
            item {
                SwitchButton(checked = s.dynamicColor, onCheckedChange = { v -> update { it.copy(dynamicColor = v) } }, modifier = itemMod(), transformation = SurfaceTransformation(spec),
                    icon = { Icon(Icons.Filled.Palette, null) }, secondaryLabel = { Text("Dynamische kleuren") }) { Text("Wijzerplaatkleur") }
            }
        }
    }
}
```
Also make `MainActivity` read `dynamicColor`: `val s by graph.settings.settings.collectAsState(initial = Settings()); WindesheimTheme(dynamic = s.dynamicColor) { ... }`.

- [ ] **Step 5: Remove the debug key seeding from `App.kt`. Run tests → PASS. Install; go Instellingen → Rooster koppelen → Sleutel typen; enter the GUID with the emulator keyboard; expect the success dialog "175 lessen geladen" and the Today screen filled.**

- [ ] **Step 6: Commit** — `feat: settings and iCal key linking with RemoteInput`.

---

### Task 12: Background refresh + departure notification

**Files:**
- Create: `work/RefreshWorker.kt`, `work/DepartureNotifier.kt`
- Modify: `App.kt` (schedule), `AndroidManifest.xml` (nothing extra; POST_NOTIFICATIONS already declared)
- Test: `work/DepartureNotifierTest.kt` (pure scheduling logic)

**Interfaces:**
- Produces: `object DepartureSchedule { fun notifyAt(advice: TravelAdvice, leadMinutes: Int = 10): Long? }` (null when leaveAt already passed), `class RefreshWorker : CoroutineWorker`.

- [ ] **Step 1: Failing test**

```kotlin
package nl.silkepilon.windesheim.work

import com.google.common.truth.Truth.assertThat
import nl.silkepilon.windesheim.domain.travel.Direction
import nl.silkepilon.windesheim.domain.travel.TravelAdvice
import org.junit.Test

class DepartureNotifierTest {
    @Test fun `notifies 10 minutes before leaveAt`() {
        val a = TravelAdvice(Direction.ToHome, 9, leaveAt = 1_000_000L, trips = emptyList(), chosen = null)
        assertThat(DepartureSchedule.notifyAt(a)).isEqualTo(1_000_000L - 10 * 60_000L)
    }
}
```

- [ ] **Step 2: Implement**

`work/DepartureNotifier.kt`:
```kotlin
package nl.silkepilon.windesheim.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import nl.silkepilon.windesheim.R
import nl.silkepilon.windesheim.domain.travel.TravelAdvice
import nl.silkepilon.windesheim.ui.components.toHm

object DepartureSchedule {
    fun notifyAt(advice: TravelAdvice, leadMinutes: Int = 10): Long? = (advice.leaveAt - leadMinutes * 60_000L).takeIf { it > 0 }
}

object DepartureNotifier {
    private const val CHANNEL = "departure"
    fun show(context: Context, advice: TravelAdvice) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Vertrek", NotificationManager.IMPORTANCE_HIGH))
        val trip = advice.chosen ?: return
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle("Vertrek om ${advice.leaveAt.toHm()}")
            .setContentText("${trip.legs.first().category} ${trip.legs.first().plannedDep.toHm()} · spoor ${trip.legs.first().actualTrack ?: "?"} · ${advice.walkMinutes} min lopen")
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
        nm.notify(1, n)
    }
}
```

`work/RefreshWorker.kt`:
```kotlin
package nl.silkepilon.windesheim.work

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.flow.first
import nl.silkepilon.windesheim.App
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.domain.travel.TravelPlanner
import java.util.concurrent.TimeUnit

/** Every 6 h: refresh lessons. On school days also fetch the trip home and, if enabled, post the departure notification when due. */
class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val g = (applicationContext as App).graph
        val s = g.settings.settings.first()
        if (s.icalKey.isBlank()) return Result.success()
        g.lessons.loadCache()
        g.lessons.refresh(s.icalKey, force = true)
        if (!s.notifyDeparture) return Result.success()
        val now = System.currentTimeMillis()
        val today = TodayPlanner.plan(g.lessons.lessons.value, now)
        val last = today.last ?: return Result.success()
        val trips = g.travel.trips(s.schoolStation, s.homeStation, last.end + s.campusWalkMinutes * 60_000L, false).getOrNull() ?: return Result.success()
        val advice = TravelPlanner.toHome(last.end, s.campusWalkMinutes, trips, now)
        val at = DepartureSchedule.notifyAt(advice) ?: return Result.success()
        if (at - now in 0..(15 * 60_000L)) DepartureNotifier.show(applicationContext, advice)
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            val periodic = PeriodicWorkRequestBuilder<RefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.KEEP, periodic)
        }
        /** One-shot at exactly notifyAt - now; called from TravelViewModel after a successful advice. */
        fun scheduleDeparture(ctx: Context, delayMs: Long) {
            val once = OneTimeWorkRequestBuilder<RefreshWorker>().setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("departure", ExistingWorkPolicy.REPLACE, once)
        }
    }
}
```
In `App.onCreate` add `RefreshWorker.schedule(this)`. In `TravelViewModel.refresh()` on success, when `settings.value.notifyDeparture` and direction is `ToHome`, call `DepartureSchedule.notifyAt(a)?.let { at -> if (at > now) RefreshWorker.scheduleDeparture(appContext, at - now) }` — give the ViewModel an `appContext: Context?` constructor parameter (null in tests) and pass `graph.context` from `MainActivity`.

- [ ] **Step 3: Run tests → PASS. Install; in Settings enable Vertrekmelding; with emulator clock at 16:20 on 2026-09-23 open Reis; after ~2 min a "Vertrek om 16:34" notification appears in the emulator's notification stream.**

- [ ] **Step 4: Commit** — `feat: periodic refresh and departure notification`.

---

### Task 13: Polish, ambient, release build, install on Pixel Watch 4

**Files:**
- Modify: `wear/build.gradle.kts` (signing), `MainActivity.kt` (keep screen content readable in ambient), `README.md` (create)

- [ ] **Step 1: README**

````markdown
# Windesheim op je pols

Wear OS 6 app (Pixel Watch 4) · Material 3 Expressive · rooster + NS-reisadvies.

## Bouwen
1. `local.properties`: `sdk.dir=...` en `NS_API_KEY=<key van apiportal.ns.nl>`
2. `./gradlew :wear:installDebug`

## Koppelen
Instellingen → Rooster koppelen → Sleutel typen → plak de GUID uit je iCal-link (`...&key=<GUID>`).

## Installeren op het horloge (ADB via Wi-Fi)
Op de watch: Instellingen → Ontwikkelaarsopties → ADB-foutopsporing + Draadloze foutopsporing.
```
adb pair <ip>:<pairport>   # code van het horloge
adb connect <ip>:<port>
./gradlew :wear:installRelease
```
````

- [ ] **Step 2: Release signing** — generate a keystore once (`keytool -genkeypair -v -keystore ~/windesheim-release.jks -alias windesheim -keyalg RSA -keysize 2048 -validity 10000`), then in `wear/build.gradle.kts`:

```kotlin
android {
    signingConfigs {
        create("release") {
            storeFile = file(localProps.getProperty("RELEASE_STORE", "$rootDir/none.jks"))
            storePassword = localProps.getProperty("RELEASE_STORE_PW", "")
            keyAlias = "windesheim"
            keyPassword = localProps.getProperty("RELEASE_KEY_PW", "")
        }
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("release") } }
}
```
and add `RELEASE_STORE=/home/silke/windesheim-release.jks`, `RELEASE_STORE_PW=`, `RELEASE_KEY_PW=` to `local.properties`.

- [ ] **Step 3: `./gradlew :wear:assembleRelease` → success; `./gradlew :wear:testDebugUnitTest` → all green (expected total: 20 tests).**

- [ ] **Step 4: Install on the physical Pixel Watch 4 per README; verify dynamic colour follows the watch face (change watch face colour, reopen app), swipe-to-dismiss, crown scrolling, EdgeButton morphing.**

- [ ] **Step 5: Commit** — `chore: release signing and README`.

---

## Self-review against the spec

| Spec section | Task |
|---|---|
| 2.1 iCal feed, key-only storage, DESCRIPTION parsing, all-day events, 30-min/6-h refresh, offline cache | 2, 4, 12 |
| 2.2 NS trips endpoint, header, fields, 2-min cache | 9 |
| 2.3 walking time formula, campus override, GPS start point | 9, 10, 11 |
| 2.4 first/last lesson logic, margin, alternatives, countdown, notification | 9, 10, 12 |
| 3.1 Today (hero card, pills, list, Naar huis card, chips, EdgeButton) | 6 |
| 3.2 Lesson detail incl. building/floor | 8 |
| 3.3 / 3.4 Travel + train detail (auto-refresh, no refresh EdgeButton) | 10 |
| 3.5 Week vertical with separators | 8 (+10 travel rows) |
| 3.6 Settings | 11 |
| 3.7 Link via RemoteInput / phone dialog | 11 (phone = UI-only, companion is phase 2) |
| 3.8 Confirmation | 11 |
| 4 M3 Expressive theme, typography, components, motion | 5, 6 (+ all screens) |
| 5 Architecture (no Horologist, no backend) | 1, 4, 9 |
| 6 Error handling (cache label, invalid key, NS failure, no GPS) | 4, 10, 11 |
| 7 Tests (parser, planner, walk, mapper, VMs) | 2, 3, 4, 9, 10, 11, 12 |

Known simplifications (accepted, documented): bus legs come back from the NS trips endpoint only for door-to-door queries by coordinates; this plan queries station-to-station, so buses appear only if NS returns them for that pair (phase 2 adds lat/lng). Week travel rows show lesson boundaries, not real train times. "Bijgewerkt X u geleden" label is not rendered (data exists in `LessonRepository.lastUpdated`; add a `ListHeader` line in Task 6 if wanted).
