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
    }
}

rootProject.name = "Hub"

include(":app")
include(":hub-sdk")
include(":extensions:compass")
include(":extensions:game2048")
include(":extensions:calculator:plugin")
include(":extensions:unitconverter:plugin")
include(":extensions:notes:plugin")
include(":extensions:stopwatch:plugin")
include(":extensions:flashlight:plugin")
include(":extensions:qr:plugin")
include(":extensions:level:plugin")
include(":extensions:soundmeter:plugin")
