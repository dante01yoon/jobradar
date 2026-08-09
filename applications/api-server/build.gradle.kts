plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:company"))
    implementation(project(":modules:scheduling"))
    implementation(project(":modules:posting"))
    implementation(project(":modules:identity"))
    implementation(project(":modules:subscription"))
    implementation(project(":modules:notification"))
    implementation(project(":modules:search"))
    implementation(project(":modules:analytics"))
    implementation(project(":modules:cache"))
    implementation(project(":modules:deadletter"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:kafka"))
    implementation(project(":platform:redis"))
    implementation(project(":platform:observability"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework:spring-tx")

    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.springframework.boot:spring-boot-starter-jdbc")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
