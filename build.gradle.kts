plugins {
    id("java-library")
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "ru.foltinium"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()

    maven("https://repo.papermc.io/repository/maven-public/")

    maven("https://repo.projectkorra.com/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")

    compileOnly("com.projectkorra:projectkorra:1.12.0")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

tasks {

    runServer {
        minecraftVersion("1.21.11")

        jvmArgs("-Xms2G", "-Xmx2G")
    }

    processResources {
        val props = mapOf(
            "version" to version
        )

        filesMatching("plugin.yml") {
            expand(props)
        }
    }
}