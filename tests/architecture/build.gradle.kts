plugins {
    id("jobradar.java-conventions")
}

dependencies {
    testImplementation(project(":modules:company"))
    testImplementation(project(":modules:scheduling"))
    testImplementation(project(":modules:collection"))
    testImplementation(project(":modules:posting"))
    testImplementation(project(":modules:outbox"))
    testImplementation("com.tngtech.archunit:archunit-junit5:1.4.2")
}
