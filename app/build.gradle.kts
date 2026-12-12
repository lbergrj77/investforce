// Módulo do app. No AGP 9 o Kotlin já vem embutido: não é preciso aplicar o plugin kotlin-android.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Gera o código do Room (banco das ferramentas de ações)
    alias(libs.plugins.ksp)
}

// No GitHub Actions o versionCode é o número do run; localmente fica 1.
val numeroDoBuild = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

// A chave de assinatura chega pelo workflow (secrets). Sem ela, só o APK debug é gerado.
val caminhoKeystore: String? = System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.bergforce.investforce"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.bergforce.investforce"
        minSdk = 26
        targetSdk = 37
        versionCode = numeroDoBuild
        versionName = "0.10.0"
    }

    signingConfigs {
        if (caminhoKeystore != null) {
            create("release") {
                storeFile = file(caminhoKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (caminhoKeystore != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        // O lint completo roda à parte; não deixamos ele travar a geração do APK.
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // JSON dos arquivos de parâmetros (API de árvore, sem plugin do compilador)
    implementation(libs.kotlinx.serialization.json)
    // Guarda a última simulação
    implementation(libs.androidx.datastore.preferences)
    // Ações baratas e Radar de dividendos: banco local e atualização diária em segundo plano
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
