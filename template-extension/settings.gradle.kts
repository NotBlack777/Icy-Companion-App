pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Hub's SDK is published to JitPack straight from the Hub repository.
        maven("https://jitpack.io")
    }
}

rootProject.name = "hub-extension-template"
// The local SDK copy (version 1.1.0) lets the template build without JitPack or a token.
include(":hub-sdk")
include(":plugin")
