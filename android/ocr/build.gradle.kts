plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.alessiop04.utilities.ocr"
    compileSdk = 37

    defaultConfig {
        minSdk = 29
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core"))
    // Riconoscimento del testo di ML Kit "non incluso": il modello (pochi MB) lo scaricano e aggiornano
    // i Google Play services, così l'app resta leggera e il riconoscimento funziona poi senza internet.
    implementation(libs.mlkit.text.recognition)
    implementation(libs.play.services.base)

    testImplementation(libs.junit)
}
