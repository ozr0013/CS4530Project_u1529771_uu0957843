import java.util.Properties

// The Vision API key is read from local.properties (git-ignored) or a Gradle property
// (e.g. ~/.gradle/gradle.properties), so it is never committed to the repository.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val visionApiKey: String = localProperties.getProperty("VISION_API_KEY")
    ?: (project.findProperty("VISION_API_KEY") as String?)
    ?: ""

// Phase 4 images go to the class Ktor server in server/ (free) instead of Firebase Storage (paid).
// 10.0.2.2 is the host computer as seen from the Android emulator. For a USB-connected phone, set
// IMAGE_SERVER_URL=http://localhost:8080 in local.properties; the build forwards it over USB (below).
val imageServerUrl: String = localProperties.getProperty("IMAGE_SERVER_URL")
    ?: (project.findProperty("IMAGE_SERVER_URL") as String?)
    ?: "http://10.0.2.2:8080"

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Firebase config (google-services.json) is git-ignored like the Vision key, so each
// teammate drops their own copy into app/. Without it the app still builds, and the
// cloud features show a "Firebase is not configured" message instead of crashing.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("app/google-services.json not found: building without Firebase. See README > Phase 4.")
}

android {
    namespace = "com.cs4530.drawingapp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.cs4530.drawingapp"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "VISION_API_KEY", "\"$visionApiKey\"")
        buildConfigField("String", "IMAGE_SERVER_URL", "\"$imageServerUrl\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.gson)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Forwards port 8080 on every USB-connected device to this computer's image server, so a phone can
// use http://localhost:8080 on any network. Best effort: does nothing if no device is connected.
val adbReverseImageServer by tasks.registering {
    val adb = androidComponents.sdkComponents.adb
    doLast {
        val adbPath = adb.get().asFile.absolutePath
        fun run(vararg args: String): String = try {
            val process = ProcessBuilder(adbPath, *args).redirectErrorStream(true).start()
            process.inputStream.bufferedReader().readText().also { process.waitFor() }
        } catch (e: Exception) {
            ""
        }
        run("devices").lines().drop(1)
            .filter { it.endsWith("\tdevice") }
            .map { it.substringBefore('\t') }
            .forEach { serial -> run("-s", serial, "reverse", "tcp:8080", "tcp:8080") }
    }
}
tasks.named("preBuild") { dependsOn(adbReverseImageServer) }
