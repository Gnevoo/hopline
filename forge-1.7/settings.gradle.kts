// Forge 1.7.10 needs RetroFuturaGradle (ModDevGradle starts at 1.17, Architectury Loom at 1.14) and MCP names.
// The main build runs this one through :1.7.10-forge.
pluginManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" } }
            filter { includeGroupAndSubgroups("com.gtnewhorizons") }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    versionCatalogs { create("libs") { from(files("../gradle/libs.versions.toml")) } }
}

rootProject.name = "hopline-forge-1.7"
