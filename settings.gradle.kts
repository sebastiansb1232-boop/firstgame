pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ElementosGame"

// core    -> todo el juego (Kotlin + libGDX, comun a todas las plataformas)
// android -> lanzador Android (el que ejecutas en el telefono/emulador)
// lwjgl3  -> lanzador de PC para probar rapido sin emulador (opcional)
include(":core", ":android", ":lwjgl3")
