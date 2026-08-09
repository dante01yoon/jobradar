plugins {
    id("jobradar.java-conventions")
}

dependencies {
    implementation(project(":modules:collection"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("org.springframework:spring-context")
}
