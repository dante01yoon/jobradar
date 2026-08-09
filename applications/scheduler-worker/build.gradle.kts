plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:scheduling"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:observability"))

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
