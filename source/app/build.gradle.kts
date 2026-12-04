import java.util.Base64
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 签名来源：环境变量（CI Secrets） > local.properties（本地私有，不入库） > debug 签名
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun signingValue(localKey: String, envKey: String): String? =
    System.getenv(envKey)?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty(localKey)?.takeIf { it.isNotBlank() }

val keystoreBase64 = signingValue("signing.keyStoreBase64", "SIGNING_KEY_STORE_BASE64")
val keystorePath = signingValue("signing.keyStore", "SIGNING_KEY_STORE")

val releaseKeystore: File? = when {
    keystoreBase64 != null ->
        layout.buildDirectory.file("ci-release.jks").get().asFile.also {
            it.parentFile.mkdirs()
            it.writeBytes(Base64.getMimeDecoder().decode(keystoreBase64))
        }
    keystorePath != null -> file(keystorePath)
    else -> null
}

val releaseStorePassword = signingValue("signing.storePassword", "SIGNING_STORE_PASSWORD")
val releaseKeyAlias = signingValue("signing.keyAlias", "SIGNING_KEY_ALIAS") ?: "longli928"
val releaseKeyPassword = signingValue("signing.keyPassword", "SIGNING_KEY_PASSWORD")

val hasReleaseSigning = releaseKeystore != null &&
    !releaseStorePassword.isNullOrBlank() && !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "com.ShiWen"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "com.ShiWen"
        minSdk = 21
        targetSdk = 28
        versionCode = 323
        versionName = "1.1.3"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.viewpager:viewpager:1.0.0")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.2.0")
    implementation("com.google.android.material:material:1.12.0")

    // v255：锁屏主界面 Compose 重写（BOM 2024.02.02 = UI 1.6.2，支持 minSdk 21）
    implementation(platform("androidx.compose:compose-bom:2024.02.02"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("dev.chrisbanes.haze:haze:0.6.2")
    implementation("androidx.activity:activity-compose:1.8.2")
}
