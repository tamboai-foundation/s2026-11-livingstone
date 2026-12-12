allprojects {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://www.jitpack.io") } // android-spatialite, dépendance transitive de TModeler
    }

    // Certains plugins (file_picker, pdfx) embarquent un Kotlin Gradle Plugin
    // trop ancien pour Gradle 9. On aligne tout le monde sur la version de l'app.
    buildscript {
        configurations.all {
            resolutionStrategy.eachDependency {
                if (requested.group == "org.jetbrains.kotlin" &&
                    requested.name.startsWith("kotlin-gradle-plugin")
                ) {
                    useVersion("2.4.20")
                }
            }
        }
    }
}

val newBuildDir: Directory =
    rootProject.layout.buildDirectory
        .dir("../../build")
        .get()
rootProject.layout.buildDirectory.value(newBuildDir)

subprojects {
    val newSubprojectBuildDir: Directory = newBuildDir.dir(project.name)
    project.layout.buildDirectory.value(newSubprojectBuildDir)
}

// file_picker 11 ne compile plus son Kotlin quand AGP >= 9 et que le Kotlin
// intégré est désactivé (android.builtInKotlin=false). On réapplique KGP.
subprojects {
    if (name == "file_picker") {
        pluginManager.withPlugin("com.android.library") {
            if (!pluginManager.hasPlugin("org.jetbrains.kotlin.android")) {
                pluginManager.apply("org.jetbrains.kotlin.android")
            }
        }
    }
}
subprojects {
    project.evaluationDependsOn(":app")
}

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

