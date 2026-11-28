// Espelho público do Google para o Maven Central: evita o limite de requisições (HTTP 429) do repo oficial.
val centralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven(centralMirror)
        google()
        mavenCentral()
    }
}
rootProject.name = "Boc-tv"
include(":app")
