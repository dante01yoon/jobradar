plugins {
    base
}

group = "com.jobradar"
version = "0.1.0-SNAPSHOT"

tasks.wrapper {
    gradleVersion = "9.6.1"
    distributionType = Wrapper.DistributionType.BIN
}
