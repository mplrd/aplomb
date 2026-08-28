// AGP 9 applique lui-meme le support Kotlin : le plugin
// `org.jetbrains.kotlin.android` est devenu une erreur de configuration.
// Voir https://kotl.in/gradle/agp-built-in-kotlin
plugins {
    id("com.android.application")
}

android {
    namespace = "fr.aplomb.proto"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.aplomb.proto"
        // API 24 : le prototype doit tourner sur un appareil d'entrée de gamme
        // ancien, qui est justement celui dont on veut connaître le
        // magnétomètre. Un proto qui n'installe que sur le téléphone récent du
        // développeur répondrait à la mauvaise question.
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "proto"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        // Debug uniquement, et c'est délibéré : ce prototype ne sera jamais
        // livré à personne. Pas de R8, pas de signature, rien à configurer.
        getByName("debug") {
            isMinifyEnabled = false
        }
    }
}

// Aucune dépendance. Ni AndroidX, ni Compose, ni bibliothèque de graphique.
// L'interface est construite à la main dans MainActivity : c'est ce qui rend le
// build instantané et le code entièrement lisible d'un seul tenant.
dependencies {
}
