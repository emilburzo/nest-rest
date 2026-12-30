plugins {
    kotlin("jvm") version "2.5.0"
    application
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.emilburzo.nest"
version = "1.0"

repositories {
    mavenCentral()
}

val ktorVersion = "3.6.3"

dependencies {
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-jackson:$ktorVersion")
    implementation("io.ktor:ktor-client-cio:$ktorVersion")
    implementation("com.google.protobuf:protobuf-java:4.37.1")
    implementation("ch.qos.logback:logback-classic:1.6.10")
    testImplementation(kotlin("test-junit5"))
    testImplementation("io.ktor:ktor-client-mock:$ktorVersion")
    testImplementation("io.ktor:ktor-server-test-host:$ktorVersion")
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("ServerKt")
}

tasks.test {
    useJUnitPlatform()
}

tasks.shadowJar {
    archiveBaseName.set("nest-rest")
    duplicatesStrategy = DuplicatesStrategy.INCLUDE // or the service files are dropped before they're merged
    mergeServiceFiles()
}
