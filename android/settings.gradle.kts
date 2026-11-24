pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // NewPipeExtractor (e la sua dipendenza nanojson) si pubblicano solo su JitPack
        maven("https://jitpack.io") {
            content { includeGroupByRegex("com\\.github\\..*") }
        }
    }
}

rootProject.name = "utilities"
include(":app") // l'app: home, scelta degli strumenti, condivisioni, aggiornamenti
include(":core") // parti comuni a tutti gli strumenti: grafica, lavori in background, utilità
// Uno per strumento: per aggiungerne uno, nuovo modulo + voce in Catalog (core) e in Tools (app)
include(":youtube") // Scarica video
include(":ocr") // Testo da foto
