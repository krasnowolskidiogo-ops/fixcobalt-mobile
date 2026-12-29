import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val appVersionCode = (versionProps.getProperty("VERSION_CODE") ?: "1").trim().toInt()
val appVersionName = (versionProps.getProperty("VERSION_NAME") ?: "1.0.0").trim()
val coreVersion = Regex("(?m)^version\\s*=\\s*\"([^\"]+)\"")
    .find(rootProject.file("rust-core/Cargo.toml").readText())
    ?.groupValues
    ?.get(1)
    ?: "1.0.0"

android {
    namespace = "com.fixcobalt.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.fixcobalt.app"
        minSdk = 29
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "GITHUB_REPO", "\"krasnowolskidiogo-ops/fixcobalt-mobile\"")
        buildConfigField("String", "CORE_VERSION", "\"$coreVersion\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    // Assinatura: chave fixa guardada FORA do repositório.
    // Local: variáveis FIXCOBALT_KEYSTORE, FIXCOBALT_KEYSTORE_PASSWORD, FIXCOBALT_KEY_ALIAS, FIXCOBALT_KEY_PASSWORD.
    // CI: mesmas variáveis vindas dos Secrets do GitHub.
    val keystorePath = System.getenv("FIXCOBALT_KEYSTORE")
    val releaseKeystore = if (!keystorePath.isNullOrBlank()) file(keystorePath) else null
    if (releaseKeystore != null && releaseKeystore.exists()) {
        signingConfigs {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("FIXCOBALT_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("FIXCOBALT_KEY_ALIAS") ?: "fixcobalt"
                keyPassword = System.getenv("FIXCOBALT_KEY_PASSWORD") ?: ""
            }
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
