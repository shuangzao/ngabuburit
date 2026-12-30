plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.android); alias(libs.plugins.ksp); alias(libs.plugins.hilt) }
android {
    namespace = "com.nezha.ngabuburit"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.nezha.ngabuburit"
        minSdk = 26; targetSdk = 35; versionCode = 6; versionName = "0.1.5"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        buildConfigField("String", "API_BASE", "\"http://109.123.235.168:30043/ngabuburit/\"")
        buildConfigField("String", "WS_URL", "\"ws://109.123.235.168:30043/ngabuburit-ws\"")
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("debug"); isMinifyEnabled = true; isShrinkResources = true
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
    testImplementation(libs.junit)
}
