plugins {
    id("jobradar.java-conventions")
}

dependencies {
    implementation(project(":modules:collection"))
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework:spring-context")
}
