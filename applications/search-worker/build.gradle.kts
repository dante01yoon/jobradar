plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:search"))
    implementation(project(":modules:posting"))
    implementation(project(":modules:outbox"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:kafka"))
    implementation(project(":platform:observability"))
    implementation("org.springframework.boot:spring-boot-starter-kafka")
}
