plugins {
    application
    java
}

java {
    toolchain {
        languageVersion.set(org.gradle.jvm.toolchain.JavaLanguageVersion.of(25))
    }
}

application {
    mainClass.set("com.example.offheap.cli.Main")
}

tasks.named<Jar>("jar") {
    manifest {
        attributes["Main-Class"] = "com.example.offheap.cli.Main"
    }
}

tasks.named<JavaExec>("run") {
    jvmArgs("-Xmx512m")
}

repositories {
    mavenCentral()
}

dependencies {
    // No production dependencies; FFM API is in java.base (Java 22+)
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
