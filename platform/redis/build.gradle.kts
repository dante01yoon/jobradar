plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:cache"))
    implementation(project(":modules:collection"))
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
