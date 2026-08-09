plugins {
    id("jobradar.spring-boot-application")
}

dependencies {
    implementation(project(":modules:scheduling"))
    implementation(project(":platform:mysql"))
    implementation(project(":platform:observability"))
}
