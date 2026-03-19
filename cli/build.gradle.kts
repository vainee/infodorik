plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("com.example.cli.MainKt")
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
    System.getProperty("odorik.user")?.let { systemProperty("odorik.user", it) }
    System.getProperty("odorik.password")?.let { systemProperty("odorik.password", it) }
}

dependencies {
    implementation(project(":sdk"))
    implementation(libs.kotlinx.coroutines)
}
