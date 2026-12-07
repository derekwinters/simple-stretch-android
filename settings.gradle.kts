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
        // coldfront-ui, the shared design system (issue #111), from GitHub Packages, which asks for
        // credentials on every download even of a public package: `gpr.user`/`gpr.key` in
        // ~/.gradle/gradle.properties on a developer's machine (a token with read:packages only,
        // never committed), GITHUB_ACTOR/GITHUB_TOKEN in CI. Only its own group is sent here.
        maven {
            name = "coldfrontUi"
            url = uri("https://maven.pkg.github.com/derekwinters/coldfront-ui")
            credentials {
                username = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                password = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
            }
            content { includeGroup("com.derekwinters.coldfront") }
        }
    }
}

rootProject.name = "Stretch"
include(":app")
