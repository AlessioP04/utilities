import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Chiave di firma della release: dalle variabili d'ambiente (CI, vedi .github/workflows/release.yml)
 * oppure da android/keystore.properties (build locali, file ignorato da git). Senza, si usa la chiave di debug.
 */
val releaseKey: Map<String, String>? = run {
    val env = System.getenv()
    if (env["ANDROID_KEYSTORE_FILE"] != null) {
        return@run mapOf(
            "storeFile" to env.getValue("ANDROID_KEYSTORE_FILE"),
            "storePassword" to env.getValue("ANDROID_KEYSTORE_PASSWORD"),
            "keyAlias" to env.getValue("ANDROID_KEY_ALIAS"),
        )
    }
    val file = rootProject.file("keystore.properties")
    if (!file.exists()) return@run null
    val props = Properties().apply { file.inputStream().use(::load) }
    props.stringPropertyNames().associateWith { props.getProperty(it) }
}

/** Versione: dal tag (es. -PappVersion=0.2.0 nel workflow di release), altrimenti quella di sviluppo. */
val appVersion = (findProperty("appVersion") as String?) ?: "0.1.0"
val appVersionCode = appVersion.split(".").map { it.toInt() }.let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }

android {
    namespace = "io.github.alessiop04.utilities"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.alessiop04.utilities"
        minSdk = 29 // MediaStore con RELATIVE_PATH: si salva in galleria senza permessi di scrittura
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
        buildConfigField("String", "REPO", "\"AlessioP04/utilities\"")
    }

    signingConfigs {
        if (releaseKey != null) create("release") {
            storeFile = file(releaseKey.getValue("storeFile"))
            storePassword = releaseKey.getValue("storePassword")
            keyAlias = releaseKey.getValue("keyAlias")
            keyPassword = releaseKey["keyPassword"] ?: releaseKey.getValue("storePassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    androidResources {
        localeFilters += "it" // l'app parla solo italiano: via le traduzioni delle librerie
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true // richiesto da NewPipeExtractor sotto Android 13
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("META-INF/*.version", "META-INF/**/*.kotlin_builtins", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":youtube"))
    implementation(project(":ocr"))

    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
}
