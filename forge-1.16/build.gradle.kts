import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.jar.JarFile
import net.fabricmc.loom.task.RemapJarTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.architectury.loom)
    alias(libs.plugins.kotlin.jvm)
    // Only its ShadowJar task class is used
    alias(libs.plugins.shadow) apply false
}

// Everything version-specific comes from the main build (build.forge16.gradle.kts).
fun fromMain(name: String): String = providers.gradleProperty("hopline.$name").get()
val generated = file(fromMain("sources"))

val minecraft = fromMain("minecraft")

version = fromMain("mod_version")
base.archivesName = "hopline-forge-$minecraft"
layout.buildDirectory = file(fromMain("build"))

val shade: Configuration by configurations.creating { isTransitive = false }
/** Goes into the jar with its own names, for other mods to use too (1.13.2 only). */
val carried: Configuration by configurations.creating { isTransitive = false }

repositories {
    mavenCentral()
    maven("https://maven.minecraftforge.net/") { name = "MinecraftForge" }
    // The voice mods' APIs, compile only (see build.forge.gradle.kts)
    exclusiveContent {
        forRepository { maven("https://maven.maxhenkel.de/repository/public") { name = "henkelmax" } }
        filter { includeGroup("de.maxhenkel.voicechat") }
    }
    exclusiveContent {
        forRepository { maven("https://repo.plasmoverse.com/releases") { name = "plasmoverse" } }
        filter { includeGroupAndSubgroups("su.plo.voice") }
    }
}

sourceSets {
    main {
        java.setSrcDirs(listOf(generated.resolve("main/java"), file("src-$minecraft/java")))
        java.exclude("dev/hopline/fabric/**", "dev/hopline/neoforge/**")
        resources.setSrcDirs(listOf(generated.resolve("main/resources"), file("src-$minecraft/resources")))
    }
    test {
        java.setSrcDirs(emptyList<File>())
        resources.setSrcDirs(listOf(generated.resolve("test/resources")))
    }
}
kotlin.sourceSets {
    main {
        kotlin.setSrcDirs(listOf(generated.resolve("main/kotlin"), generated.resolve("main/java")))
        if (minecraft == "1.16.5") kotlin.exclude("dev/hopline/compat/legacy/Before116.kt")
        else kotlin.exclude("dev/hopline/compat/legacy/GuiGraphics.kt", "dev/hopline/compat/legacy/Widgets.kt")
    }
    test { kotlin.setSrcDirs(listOf(generated.resolve("test/kotlin"))) }
}

// Mojang has no names for 1.13.2: they are worked out here (see DECISIONS.md)
if (minecraft == "1.13.2") apply(from = "mappings-1.13.2.gradle.kts")
val mappings1132 by lazy { extra["mappings1132"] as File }
if (minecraft == "1.13.2") {
    // Loom looks here before it asks Mojang
    val known = dev.architectury.loom.forge.dependency.SrgProvider::class.java.getDeclaredField("mojmapTsrg2Map")
    known.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    (known.get(null) as MutableMap<String, java.nio.file.Path>)[minecraft] = mappings1132.resolve("mojmap.tsrg2").toPath()
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")
    if (minecraft == "1.13.2") mappings(files(mappings1132.resolve("mappings.jar"))) else mappings(loom.officialMojangMappings())
    "forge"("net.minecraftforge:forge:${fromMain("forge")}")

    // Forge has carried Mixin since 1.15.2; on 1.14.4 players install MixinBootstrap, which brings it (see DECISIONS.md)
    if (minecraft in listOf("1.13.2", "1.14.4")) compileOnly("org.spongepowered:mixin:0.8.2")

    // On 1.13.2 there is nothing to install: Hopline carries it, with the parts of ASM Forge leaves out
    if (minecraft == "1.13.2") {
        carried("org.spongepowered:mixin:0.8.2") { isTransitive = false }
        carried("org.ow2.asm:asm-util:6.2") { isTransitive = false }
        carried("org.ow2.asm:asm-analysis:6.2") { isTransitive = false }
    }

    // Kotlin for Forge is far behind the Kotlin this project uses, and Java 8 lacks the cryptography:
    // the jar carries relocated copies of both, the cryptography trimmed to what is used.
    shade("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    shade(libs.bouncycastle)
    compileOnly(libs.bouncycastle)
    compileOnly(libs.voicechat.api)
    compileOnly(libs.bundles.plasmo.api) { isTransitive = false }

    testImplementation(libs.voicechat.api)
    testImplementation(libs.bundles.plasmo.api) { isTransitive = false }
    testImplementation(libs.bouncycastle)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.kotlin.test.junit5)
}

loom {
    if (minecraft == "1.13.2") noIntermediateMappings()
    mixin {
        useLegacyMixinAp = true
        defaultRefmapName = "hopline.refmap.json"
    }
    forge {
        mixinConfig("hopline.mixins.json", "hopline.forge.mixins.json")
    }
}

java { toolchain { languageVersion = JavaLanguageVersion.of(8) } }

kotlin {
    jvmToolchain(8)
    compilerOptions { jvmTarget = JvmTarget.JVM_1_8 }
}

val mixinConfigs = "hopline.mixins.json,hopline.forge.mixins.json"

tasks {
    test {
        useJUnitPlatform()
        systemProperty("hopline.relays", "off")
    }

    processResources {
        val props = listOf(
            "mod_id", "mod_name", "version", "description", "mod_author", "license", "credits",
            "forge_range", "kotlin_dependency", "minecraft_version_range", "mixin_java", "pack_fields",
        ).associateWith { providers.gradleProperty("hopline.res.$it").getOrElse("") }
        inputs.properties(props)
        filesMatching(listOf("META-INF/mods.toml", "*.mixins.json", "pack.mcmeta")) { expand(props) }
        filesMatching("*.mixins.json") {
            filter { it.replace("\"required\": true,", "\"required\": true, \"refmap\": \"hopline.refmap.json\",") }
        }
        exclude("fabric.mod.json", "hopline.fabric.mixins.json", "META-INF/neoforge.mods.toml", "hopline.neoforge.mixins.json")
    }

    withType<Jar> {
        from("../LICENSE") { rename { "${it}_Hopline" } }
        from("../NOTICE.md") { rename { "NOTICE_Hopline.md" } }
        from("../licenses/GPL-3.0.txt") { rename { "GPL-3.0_Hopline.txt" } }
        from("../THIRD_PARTY_NOTICES.md") { rename { "THIRD_PARTY_NOTICES_Hopline.md" } }
    }

    val shadedJar = register<ShadowJar>("shadedJar") {
        archiveClassifier = "shaded"
        destinationDirectory = layout.buildDirectory.dir("devlibs")
        configurations = listOf(shade)
        addMultiReleaseAttribute = false
        manifest.attributes("MixinConfigs" to mixinConfigs)
        from(sourceSets.main.map { it.output })
        from({ carried.map { zipTree(it) } }) { include("org/**"); exclude("org/spongepowered/tools/**") }
        relocate("kotlin", "dev.hopline.shadow.kotlin")
        relocate("org.bouncycastle", "dev.hopline.shadow.bouncycastle")
        exclude(
            "META-INF/*.kotlin_module", "**/*.kotlin_builtins", "META-INF/versions/**", "META-INF/maven/**",
            "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/services/java.security.Provider", "org/bouncycastle/**/*.properties",
        )
        sourceSetsClassesDirs.from(sourceSets.main.map { it.output.classesDirs })
        // All of Kotlin: the mods built on Hopline use this copy, each a different part of it
        minimize { exclude(dependency("org.jetbrains.kotlin:kotlin-stdlib:.*")) }
    }

    // What other mods compile against: the same classes with the usual names of the libraries (see DECISIONS.md)
    register<RemapJarTask>("remapApiJar") {
        // Both use the same mappings service: together, one can close its files while the other reads them
        mustRunAfter("remapJar")
        inputFile = jar.flatMap { it.archiveFile }
        archiveClassifier = "api"
    }

    named<RemapJarTask>("remapJar") {
        inputFile = shadedJar.flatMap { it.archiveFile }
        doLast {
            // Without these Forge loads the mod but none of its mixins, and says nothing, or cannot apply them
            JarFile(archiveFile.get().asFile).use { jar ->
                check(jar.manifest.mainAttributes.getValue("MixinConfigs") == mixinConfigs) { "MixinConfigs is missing from the manifest" }
                for (config in mixinConfigs.split(",") + "hopline.refmap.json") {
                    val text = jar.getInputStream(checkNotNull(jar.getEntry(config)) { "$config is missing" }).bufferedReader().readText()
                    check(!config.endsWith(".mixins.json") || "hopline.refmap.json" in text) { "$config does not name the refmap" }
                }
            }
        }
    }
}
