plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:posting"))
    implementation(project(":modules:collection"))
    implementation(project(":modules:scheduling"))
    implementation(project(":modules:outbox"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:kafka"))
    implementation(project(":platform:observability"))
}
