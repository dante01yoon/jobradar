plugins {
    id("jobradar.java-conventions")
}

dependencies {
    implementation(project(":modules:posting"))
    implementation(project(":modules:outbox"))
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework:spring-context")
}
