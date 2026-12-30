plugins {
    alias(libs.plugins.kotlin.jpa)
}

dependencies {
    implementation(project(":domain"))

    // jpa
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.bundles.querydsl)

    // password hashing
    implementation(libs.spring.security.crypto)

    // JDBC Driver
    runtimeOnly(libs.mysql)
    runtimeOnly(libs.h2)
}
