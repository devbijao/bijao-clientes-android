import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

// Maps API key: `secrets.properties` (gitignorado, con la key real) pisa a
// `secrets.defaults.properties` (versionado, vacío) si existe -- mismo patrón
// que usa el sample oficial de maps-compose, sin necesitar su plugin de
// Gradle aparte. La key es la MISMA que ya usan el frontend y el backend del
// monorepo (`GOOGLE_MAPS_API_KEY` en `backend/.env`); falta restringirla por
// paquete+SHA-1 de Android en Google Cloud Console (paso manual pendiente).
val secretsProperties = Properties().apply {
    val defaults = rootProject.file("secrets.defaults.properties")
    val local = rootProject.file("secrets.properties")
    if (defaults.exists()) load(defaults.inputStream())
    if (local.exists()) load(local.inputStream())
}

// Firma de release (upload key de Google Play). `keystore.properties` vive en la
// raíz del repo, está gitignorado y apunta a un `.jks` guardado FUERA del repo
// (ver `keystore.properties.example`). Sin ese archivo el release se compila
// sin firmar: `assembleDebug` y el desarrollo diario no dependen de la llave.
// La llave de firma real la custodia Google (Play App Signing); esta es solo la
// de subida, y si se pierde se puede pedir un reseteo desde Play Console.
val keystoreProperties = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val tieneFirmaRelease = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { !keystoreProperties.getProperty(it).isNullOrBlank() }

android {
    namespace = "app.bijao.clientes"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.bijao.clientes"
        // DA5 del plan: API 26 cubre ~98%+ de dispositivos activos y ya
        // trae notification channels / adaptive icons nativos.
        minSdk = 26
        targetSdk = 37
        versionCode = 18
        versionName = "1.2.1"
        // Símbolos de las librerías nativas (solo trae libandroidx.graphics.path.so de
        // Compose) dentro del AAB: quita la advertencia de Play «sin símbolos de depuración».
        // Necesita el NDK instalado (Android Studio › SDK Manager › NDK); sin él, Gradle
        // empaqueta la librería tal cual y la advertencia sigue, pero el build no falla.
        ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        manifestPlaceholders["MAPS_API_KEY"] = secretsProperties.getProperty("MAPS_API_KEY", "")
    }

    signingConfigs {
        if (tieneFirmaRelease) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8: Play exige ofuscación ≥ 25 % antes de feb-2027 (estaba en 0 %). El
            // mapping.txt queda en app/build/outputs/mapping/release/ y se sube con el AAB
            // para desofuscar los errores. Reglas propias en proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (tieneFirmaRelease) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Sin bloque `kotlinOptions {}` -- esa extensión la aportaba el plugin
    // "kotlin-android", que ya no se aplica (Kotlin viene integrado en AGP
    // 9). El jvmTarget de Kotlin se deriva de `compileOptions` de arriba.

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    // Bloqueo con huella / rostro (F4): BiometricPrompt con el PIN del teléfono de respaldo.
    implementation(libs.androidx.biometric)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.kotlinx.serialization.json)

    // Auth nativa contra el proyecto Supabase AISLADO de Clientes (DA2) --
    // mismo JWT, mismo flujo OTP por SMS vía Bird que ya usa iOS.
    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.android)

    // Red contra el backend FastAPI compartido (DA3) -- /api/app/*, sin
    // ningún endpoint nuevo para arrancar.
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)

    // Ubicación actual, compartida entre el selector de ciudad del Onboarding
    // (Fase A2) y "cerca de mí" en Explorar (Fase A3).
    implementation(libs.play.services.location)

    // Mapa del directorio (Fase A3, §1.1 del plan) -- Maps SDK vía Compose.
    implementation(libs.maps.compose)
    implementation(libs.play.services.maps)

    // Logos/portadas de negocios (Fase A3+) -- equivalente de `AsyncImage` de SwiftUI.
    implementation(libs.coil.compose)

    // Generador de QR de identidad (Fase A4, §1.2) -- equivalente de EFQRCode en iOS.
    implementation(libs.zxing.core)

    // Push de Android (F5 de MDs/plan_apps_release_b15_vc16.md): SOLO Firebase Messaging, con
    // su BoM. Nada de Analytics ni de otro SDK de Firebase, para que la ficha de «Seguridad de
    // los datos» de Play cambie lo mínimo. El `default_web_client_id` que genera el plugin no
    // se usa: el login con Google va por Supabase en el navegador.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // Pruebas en la JVM (la migración de la sesión cifrada).
    testImplementation(libs.junit)
}
