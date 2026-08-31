// Prototype autonome : aucun lien avec le projet Flutter d'Aplomb, qui n'existe
// pas encore. Versions alignées sur celles déjà résolues par Cékoi sur cette
// machine, pour que le premier build ne dépende de rien à télécharger.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

plugins {
    id("com.android.application") version "9.0.1" apply false
}

rootProject.name = "aplomb-proto-magnetometre"

include(":app")
