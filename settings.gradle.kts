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
        maven("https://repo1.maven.org/maven2") {
            content { includeGroup("top.yukonga.miuix.kmp") }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "SSHbox"
include(":app")
