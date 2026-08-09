pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "jobradar"

include(
    ":applications:api-server",
    ":applications:scheduler-worker",
    ":applications:collector-worker",
    ":applications:processing-worker",
    ":applications:outbox-relay",
    ":modules:company",
    ":modules:scheduling",
    ":modules:collection",
    ":modules:posting",
    ":modules:outbox",
    ":modules:identity",
    ":modules:subscription",
    ":adapters:source-fixture",
    ":platform:mysql",
    ":platform:kafka",
    ":platform:observability",
    ":tests:architecture",
    ":tests:integration",
)
