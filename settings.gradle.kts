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
    ":applications:notification-worker",
    ":applications:search-worker",
    ":applications:analytics-worker",
    ":modules:company",
    ":modules:scheduling",
    ":modules:collection",
    ":modules:posting",
    ":modules:outbox",
    ":modules:identity",
    ":modules:subscription",
    ":modules:notification",
    ":modules:search",
    ":modules:analytics",
    ":modules:cache",
    ":modules:deadletter",
    ":adapters:source-fixture",
    ":adapters:source-api",
    ":adapters:source-document",
    ":platform:mysql",
    ":platform:kafka",
    ":platform:redis",
    ":platform:observability",
    ":tests:architecture",
    ":tests:integration",
)
