plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:collection"))
    implementation(project(":modules:scheduling"))
    implementation(project(":modules:outbox"))
    implementation(project(":adapters:source-fixture"))
    implementation(project(":adapters:source-api"))
    implementation(project(":adapters:source-document"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:kafka"))
    implementation(project(":platform:redis"))
    implementation(project(":platform:observability"))

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
