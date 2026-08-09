plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:outbox"))
    implementation("org.springframework.kafka:spring-kafka")
    testImplementation("org.springframework.kafka:spring-kafka-test")
    testImplementation("org.testcontainers:testcontainers-kafka")
}
