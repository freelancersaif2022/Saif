pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        gradlePluginPortal { content { excludeGroupByRegex("org\\.jetbrains.*|org\\.apache.*|org\\.ow2.*|com\\.google.*|org\\.bouncycastle.*|commons-.*") } }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2")
    }
}
rootProject.name = "Stratodive"
include(":app")
