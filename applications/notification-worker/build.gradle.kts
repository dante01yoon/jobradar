plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:notification"))
    implementation(project(":modules:subscription"))
    implementation(project(":modules:posting"))
    implementation(project(":modules:outbox"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:kafka"))
    implementation(project(":platform:observability"))
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework.boot:spring-boot-starter-kafka")

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
