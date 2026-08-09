plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:subscription"))
    implementation(project(":modules:posting"))
    implementation(project(":modules:outbox"))
    implementation(project(":modules:identity"))
    implementation("org.springframework:spring-context")
    implementation("org.springframework:spring-tx")
    implementation("org.springframework.boot:spring-boot-autoconfigure")
}
