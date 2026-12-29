import groovy.json.JsonSlurper
import org.gradle.api.JavaVersion

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.pikiew"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.michaelttps.pikiew"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

// Fail closed: never let the development build use the legacy Firebase configuration.
val debugFirebaseConfig = layout.projectDirectory.file("src/debug/google-services.json").asFile
val rootFirebaseConfig = layout.projectDirectory.file("google-services.json").asFile
val mainFirebaseConfig = layout.projectDirectory.file("src/main/google-services.json").asFile

val validateDebugFirebaseConfig = tasks.register("validateDebugFirebaseConfig") {
    doLast {
        if (rootFirebaseConfig.exists() || mainFirebaseConfig.exists()) {
            throw GradleException("Remove shared google-services.json files. Use app/src/debug/google-services.json only.")
        }
        if (!debugFirebaseConfig.isFile) {
            throw GradleException("Missing app/src/debug/google-services.json. Download it from pikiew-dev-michaelttps.")
        }
        val config = JsonSlurper().parse(debugFirebaseConfig) as? Map<*, *>
            ?: throw GradleException("Invalid development Firebase configuration.")
        val projectInfo = config["project_info"] as? Map<*, *>
        if (projectInfo?.get("project_id") != "pikiew-dev-michaelttps" ||
            projectInfo?.get("project_number")?.toString() != "212559781892") {
            throw GradleException("Debug Firebase configuration must belong to pikiew-dev-michaelttps.")
        }
        val clients = config["client"] as? List<*>
        val hasDebugClient = clients.orEmpty().any { client ->
            val clientInfo = (client as? Map<*, *>)?.get("client_info") as? Map<*, *>
            val androidInfo = clientInfo?.get("android_client_info") as? Map<*, *>
            androidInfo?.get("package_name") == "com.michaelttps.pikiew.dev"
        }
        if (!hasDebugClient) {
            throw GradleException("Missing Android client com.michaelttps.pikiew.dev in development Firebase configuration.")
        }
    }
}

val validateReleaseFirebaseConfig = tasks.register("validateReleaseFirebaseConfig") {
    doLast {
        throw GradleException("Release builds are disabled until a separate production Firebase project is configured.")
    }
}

tasks.matching { it.name == "processDebugGoogleServices" }.configureEach {
    dependsOn(validateDebugFirebaseConfig)
}
tasks.matching { it.name == "processReleaseGoogleServices" }.configureEach {
    dependsOn(validateReleaseFirebaseConfig)
}


dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.activity.compose)
    // Upgrade the transitive Fragment dependency required by Activity Result APIs.
    implementation(libs.androidx.fragment)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.material.icons)
    implementation(libs.coil.compose)
    implementation(libs.okhttp)
}
