plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:company"))
    implementation("org.springframework:spring-context")
    implementation("org.springframework:spring-tx")
}
