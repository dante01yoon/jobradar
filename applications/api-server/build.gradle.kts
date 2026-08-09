plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:company"))
    implementation(project(":modules:scheduling"))
    implementation(project(":modules:posting"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:observability"))
    implementation("org.springframework.boot:spring-boot-starter-web")
}
