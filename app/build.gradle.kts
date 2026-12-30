plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.android); alias(libs.plugins.ksp); alias(libs.plugins.hilt) }
android {
    namespace = "com.nezha.ngabuburit"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.nezha.ngabuburit"
        minSdk = 26; targetSdk = 35; versionCode = 9; versionName = "0.1.8"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        buildConfigField("String", "API_BASE", "\"http://109.123.235.168:30043/ngabuburit/\"")
        buildConfigField("String", "WS_URL", "\"ws://109.123.235.168:30043/ngabuburit-ws\"")
        // Web client ID dari Google Cloud Console (docs/GOOGLE_LOGIN.md).
        // Diisi lewat env/property GOOGLE_WEB_CLIENT_ID saat build rilis.
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID",
            "\"${System.getenv("GOOGLE_WEB_CLIENT_ID") ?: project.findProperty("GOOGLE_WEB_CLIENT_ID") ?: ""}\"")
    }
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_PATH")
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "ngabuburit"
                keyPassword = System.getenv("KEY_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes { release {
        // Keystore permanen dari secret CI; fallback debug hanya untuk build lokal.
        signingConfig = if (!System.getenv("KEYSTORE_PATH").isNullOrBlank())
            signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        isMinifyEnabled = true; isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = true; buildConfig = true }
    splits { abi { isEnable = false } }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    implementation(libs.androidx.core.ktx); implementation(libs.androidx.appcompat); implementation(libs.material)
    implementation(libs.androidx.fragment.ktx); implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx); implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android); ksp(libs.hilt.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.retrofit); implementation(libs.retrofit.gson); implementation(libs.okhttp)
    implementation(libs.sentry.android.core); implementation(libs.gson); implementation(libs.androidx.transition)
    implementation(libs.androidx.credentials); implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid); implementation(libs.webrtc.android)
    testImplementation(libs.junit)
}
