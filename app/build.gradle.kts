plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "eu.horus.mes"
    compileSdk = 35
    defaultConfig {
        applicationId = "eu.horus.mes"
        minSdk = 31          // Android 12 и новее, верхнего предела нет
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
    signingConfigs {
        create("rel") {
            System.getenv("KS_FILE")?.let {
                storeFile = file(it); storePassword = System.getenv("KS_PASS")
                keyAlias = System.getenv("KS_ALIAS"); keyPassword = System.getenv("KS_PASS")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (System.getenv("KS_FILE") != null) "rel" else "debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.10.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
}
