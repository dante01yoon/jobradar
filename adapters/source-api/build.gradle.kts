plugins {
    id("jobradar.java-conventions")
}

dependencies {
    implementation(project(":modules:collection"))
    implementation(project(":modules:company"))
    implementation(project(":modules:scheduling"))
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework:spring-context")
    implementation("org.jsoup:jsoup:1.22.2")
}
