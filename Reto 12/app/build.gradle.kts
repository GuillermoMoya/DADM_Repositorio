import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

/**
 * Lee la clave de la API de Gemini desde `local.properties` (que NO se sube a
 * git). Si no existe, queda una cadena vacía: la app compila igual y muestra un
 * mensaje de error claro al intentar usarla.
 */
val localProps: Properties = run {
    val props = Properties()
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { props.load(it) }
    }
    props
}
val geminiApiKey: String = localProps.getProperty("GEMINI_API_KEY", "")
// Web Client ID (OAuth) del proyecto Firebase, para el login con Google.
val defaultWebClientId: String = localProps.getProperty("DEFAULT_WEB_CLIENT_ID", "")

android {
    namespace = "co.edu.unal.reto11_chef"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "co.edu.unal.reto11_chef"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // La clave queda disponible como BuildConfig.GEMINI_API_KEY
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
        // Web Client ID para el login con Google (BuildConfig.DEFAULT_WEB_CLIENT_ID)
        buildConfigField("String", "DEFAULT_WEB_CLIENT_ID", "\"$defaultWebClientId\"")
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
        buildConfig = true
    }
}

dependencies {
    implementation(libs.activity)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)
    implementation(libs.material)

    // Firebase Authentication (versiones fijadas por el BoM) — Reto 12
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)

    // Inicio de sesión con Google mediante Credential Manager (API moderna)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
