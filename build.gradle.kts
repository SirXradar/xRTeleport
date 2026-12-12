plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.sirxradar"
version = "1.3.0"
description = "A modern, modular teleportation suite for Paper 1.21.x."

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    // bStats is bundled and relocated so it never clashes with another plugin.
    implementation("org.bstats:bstats-bukkit:3.2.1")
}

tasks {
    processResources {
        val version = project.version.toString()
        inputs.property("version", version)
        filesMatching("paper-plugin.yml") {
            expand("version" to version)
        }
    }

    compileJava {
        options.encoding = "UTF-8"
        options.release = 25
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-serial", "-Xlint:-processing"))
    }

    shadowJar {
        archiveFileName = "xRTeleport-${project.version}.jar"
        configurations = project.configurations.runtimeClasspath.map { setOf(it) }

        dependencies {
            // Merge bStats only; the Paper, Vault and PlaceholderAPI APIs stay compileOnly.
            exclude { it.moduleGroup != "org.bstats" }
        }

        // Relocate bStats so it cannot clash with another plugin that bundles it.
        relocate("org.bstats", "com.sirxradar.xrteleport.lib.bstats")
    }

    jar {
        enabled = false
    }

    build {
        dependsOn(shadowJar)
    }
}
