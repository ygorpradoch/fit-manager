import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

// a chave do Groq fica no local.properties (nao vai pro github)
// e so adicionar a linha: GROQ_API_KEY=sua_chave
val propriedadesLocais = Properties()
val arquivoLocal = rootProject.file("local.properties")
if (arquivoLocal.exists()) {
    arquivoLocal.inputStream().use { propriedadesLocais.load(it) }
}
val chaveGroq = propriedadesLocais.getProperty("GROQ_API_KEY", "")

android {
    namespace = "com.example.fitmanager"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.fitmanager"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GROQ_API_KEY", "\"$chaveGroq\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    implementation(platform("com.google.firebase:firebase-bom:34.9.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
}