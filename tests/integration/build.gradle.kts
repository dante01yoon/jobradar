plugins {
    id("jobradar.java-conventions")
}

dependencies {
    testImplementation(project(":platform:mysql"))
    testImplementation(project(":platform:kafka"))
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-kafka")
}
