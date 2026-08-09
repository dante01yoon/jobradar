plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:outbox"))
    implementation(project(":modules:deadletter"))
    implementation(project(":modules:collection"))
    implementation(project(":modules:posting"))
    implementation(project(":modules:notification"))
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework.boot:spring-boot-starter-kafka")
    testImplementation("org.springframework.kafka:spring-kafka-test")
    testImplementation("org.testcontainers:testcontainers-kafka")
}
