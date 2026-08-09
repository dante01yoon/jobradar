plugins {
    id("jobradar.java-conventions")
}

dependencies {
    implementation(project(":modules:posting"))
    implementation(project(":modules:outbox"))
    implementation("org.springframework:spring-context")
    implementation("org.springframework:spring-tx")
}
