plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:collection"))
    api(project(":modules:scheduling"))
    api(project(":modules:outbox"))
    implementation("org.springframework:spring-context")
    implementation("org.springframework:spring-tx")
}
