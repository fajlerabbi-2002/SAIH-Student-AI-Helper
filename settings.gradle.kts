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
    }
}

rootProject.name = "SAIH-Student AI Helper"
include(":app")

rootProject.buildFileName = "gradle-files/build.gradle.kts"
project(":app").buildFileName = "../gradle-files/app.build.gradle.kts"
