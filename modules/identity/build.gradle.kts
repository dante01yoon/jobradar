plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:outbox"))
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework.boot:spring-boot-autoconfigure")
    implementation("org.springframework.security:spring-security-crypto")
    implementation("org.springframework:spring-context")
    implementation("org.springframework:spring-tx")
}
