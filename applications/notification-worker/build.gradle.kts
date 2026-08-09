plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:notification"))
    implementation(project(":modules:subscription"))
    implementation(project(":modules:posting"))
    implementation(project(":modules:outbox"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:kafka"))
    implementation(project(":platform:observability"))
}
