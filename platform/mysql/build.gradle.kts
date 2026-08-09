plugins {
    id("jobradar.java-conventions")
}

dependencies {
    api(project(":modules:company"))
    api(project(":modules:scheduling"))
    api(project(":modules:collection"))
    api(project(":modules:posting"))
    api(project(":modules:outbox"))
    api(project(":modules:identity"))
    api(project(":modules:subscription"))
    api(project(":modules:notification"))
    api(project(":modules:analytics"))
    api(project(":modules:deadletter"))
    api(project(":modules:search"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}
