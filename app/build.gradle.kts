import java.util.Properties
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services") apply false
}

// Un clon sin configuración de Firebase conserva login por correo y los servicios.
val paqueteApp = "com.example.appnombre_grupox"
val configGoogle = layout.projectDirectory.file("google-services.json")
val conGoogle = configGoogle.asFile.isFile
val clienteWeb: String = if (conGoogle) {
    apply(plugin = "com.google.gms.google-services")
    val texto = providers.fileContents(configGoogle).asText.get()
    val json = JsonSlurper().parseText(texto) as Map<*, *>
    val clientes = json["client"] as? List<*> ?: emptyList<Any>()
    val cliente = clientes.filterIsInstance<Map<*, *>>().firstOrNull {
        val info = it["client_info"] as? Map<*, *>
        val android = info?.get("android_client_info") as? Map<*, *>
        android?.get("package_name") == paqueteApp
    }
    val oauth = cliente?.get("oauth_client") as? List<*> ?: emptyList<Any>()
    val web = oauth.filterIsInstance<Map<*, *>>().firstOrNull { it["client_type"].toString() == "3" }
    (web?.get("client_id") as? String)?.takeIf { it.matches(Regex("[a-zA-Z0-9._-]+")) }.orEmpty()
} else ""

val firma = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.isFile) archivo.inputStream().use { load(it) }
}

android {
    namespace = "com.example.appnombre_grupox"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = paqueteApp
        minSdk = 25
        targetSdk = 37
        versionCode = 3
        versionName = "2.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "CON_GOOGLE", conGoogle.toString())
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"" + clienteWeb + "\"")
    }
    signingConfigs {
        if (firma.isNotEmpty()) create("evaluacion") {
            storeFile = rootProject.file(firma.getProperty("storeFile"))
            storePassword = firma.getProperty("storePassword")
            keyAlias = firma.getProperty("keyAlias")
            keyPassword = firma.getProperty("keyPassword")
            storeType = "JKS"
        }
    }
    buildTypes {
        release {
            optimization { enable = false }
            if (firma.isNotEmpty()) signingConfig = signingConfigs.getByName("evaluacion")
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
    implementation(project(":negocio"))
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.compose.animation:animation")
    androidTestImplementation("androidx.test:runner:1.7.0")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("com.google.android.gms:play-services-location:21.4.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    val cameraXVersion = "1.6.2"
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
}
