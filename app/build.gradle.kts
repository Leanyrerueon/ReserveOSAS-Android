plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/*
 * Push notifications (screen 10) without the google-services Gradle plugin (a risk with AGP 9):
 * read app/google-services.json (from the Firebase console; never committed, see .gitignore) and give
 * Firebase the same string resources the plugin would make. Without the file the app still builds;
 * push is just off on that build.
 */
@Suppress("UNCHECKED_CAST")
val firebaseValues: Map<String, String> = file("google-services.json").let { f ->
    if (!f.exists()) return@let emptyMap()
    val json = groovy.json.JsonSlurper().parse(f) as Map<String, Any?>
    val project = json["project_info"] as Map<String, Any?>
    val client = (json["client"] as List<Map<String, Any?>>).first { c ->
        val info = (c["client_info"] as Map<String, Any?>)["android_client_info"] as Map<String, Any?>
        info["package_name"] == "com.ucc.reserveosas"
    }
    mapOf(
        "google_app_id" to ((client["client_info"] as Map<String, Any?>)["mobilesdk_app_id"] as String),
        "google_api_key" to ((client["api_key"] as List<Map<String, Any?>>).first()["current_key"] as String),
        "gcm_defaultSenderId" to (project["project_number"] as String),
        "project_id" to (project["project_id"] as String),
        "google_storage_bucket" to ((project["storage_bucket"] as String?) ?: ""),
    )
}

android {
    namespace = "com.ucc.reserveosas"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ucc.reserveosas"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        firebaseValues.forEach { (name, value) -> resValue("string", name, value) }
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        resValues = true   // For the Firebase values above.
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)           // Push notifications (screen 10)
    implementation(libs.play.services.code.scanner)   // QR scanner (screen 6): Google's scanner UI, no camera permission
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}