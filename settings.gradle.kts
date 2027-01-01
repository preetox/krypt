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
        maven {
            url = uri("https://maven.mozilla.org/maven2/")
            content {
                includeGroup("org.mozilla.geckoview")
                includeGroup("org.mozilla.components")
                includeGroup("org.mozilla.telemetry")
            }
        }
    }
}

rootProject.name = "KRYPT"

include(":app")
include(":core:common")
include(":core:design-system")
include(":core:storage")
include(":browser:engine-api")
include(":browser:engine-gecko")
include(":browser:tabs")
include(":privacy:request-filter")
include(":features:home")
include(":features:browser")
include(":features:tab-manager")
include(":features:settings")
