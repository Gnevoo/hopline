import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
    // Legacy Forge (MC 1.17-1.20.1): develops against Mojang mappings and reobfuscates the jar to SRG
    id("net.neoforged.moddev.legacyforge")
    kotlin("jvm")
    `maven-publish`
    id("me.modmuss50.mod-publish-plugin")
}

apply(from = rootProject.file("gradle/spanish.gradle.kts"))

version = sc.properties["mod.version"]
base.archivesName = "${sc.properties["mod.id"]}-forge-${sc.current.version}"

// Forge 1.17.1 runs on Java 16, and 1.18-1.20.1 on Java 17.
val requiredJava: JavaVersion = if (sc.current.parsed >= "1.18") JavaVersion.VERSION_17 else JavaVersion.VERSION_16
// Java 16 is no longer maintained: JDK 17 compiles for it.
val toolchainJava: Int = if (requiredJava == JavaVersion.VERSION_16) 17 else requiredJava.majorVersion.toInt()

// Kotlin for Forge stops at Kotlin 1.8 before Minecraft 1.20.1, far behind the Kotlin this project
// compiles with: those jars carry their own relocated copy of the standard library instead.
val bundlesKotlin: Boolean = sc.current.parsed < "1.20.1"
val shade: Configuration by configurations.creating { isTransitive = false }

// The other loader's entrypoints don't compile here.
sourceSets.main {
    java.exclude("dev/hopline/fabric/**")
    java.exclude("dev/hopline/neoforge/**")
}

// Stand-ins for java.net.http and newer cryptography, for Minecraft versions that run on Java 8.
if (sc.current.parsed >= "1.17") kotlin.sourceSets.main { kotlin.exclude("dev/hopline/compat/java8/**") }
// Stand-ins for the buttons Minecraft has from 1.19.4 on, and for other classes it has from 1.20 on.
if (sc.current.parsed >= "1.19.4") kotlin.sourceSets.main { kotlin.exclude("dev/hopline/compat/legacy/Widgets.kt") }
if (sc.current.parsed >= "1.20") kotlin.sourceSets.main { kotlin.exclude("dev/hopline/compat/legacy/**") }
kotlin.sourceSets.main { kotlin.exclude("dev/hopline/compat/legacy/Before116.kt") }

repositories {
    maven("https://thedarkcolour.github.io/KotlinForForge/") { name = "KotlinForForge" }
    // Simple Voice Chat's API: compile only, its plugin class is loaded by Simple Voice Chat itself.
    exclusiveContent {
        forRepository { maven("https://maven.maxhenkel.de/repository/public") { name = "henkelmax" } }
        filter { includeGroup("de.maxhenkel.voicechat") }
    }
    // Plasmo Voice's API, also compile only.
    exclusiveContent {
        forRepository { maven("https://repo.plasmoverse.com/releases") { name = "plasmoverse" } }
        filter { includeGroupAndSubgroups("su.plo.voice") }
    }
}

dependencies {
    // KFF provides the Kotlin runtime at runtime (4.13.0 bundles exactly the Kotlin this project compiles with).
    if (bundlesKotlin) {
        shade("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    } else {
        modImplementation("thedarkcolour:kotlinforforge:${sc.properties["deps.kff"]}")
    }

    // Forge 1.20.1 runs mixins on SRG names: the annotation processor writes the refmap (mojmap -> SRG)
    // that the `mixin` extension below wires into compilation and the jar.
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")

    compileOnly(libs.voicechat.api)
    compileOnly(libs.bundles.plasmo.api) { isTransitive = false }

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.voicechat.api)
    testImplementation(libs.bundles.plasmo.api) { isTransitive = false }
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.kotlin.test.junit5)
}

legacyForge {
    enable {
        forgeVersion = sc.properties["deps.forge"]
        // On CI the plugin skips recompiling Minecraft by default. For 1.18.2 that leaves Forge's original
        // signature on remapped classes, and the tests can't load them (SHA-256 digest error).
        if (sc.current.parsed < "1.19") isDisableRecompilation = false
    }

    mods {
        register(sc.properties["mod.id"]) {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        register("client") {
            gameDirectory = rootProject.file("run")
            client()
        }
        // Headless smoke test: loads the server-side classes so their mixins get applied.
        register("server") {
            gameDirectory = rootProject.file("run-server")
            server()
        }
    }
}

// The tests use Minecraft/Netty classes (e.g. payload codecs).
legacyForge.addModdingDependenciesTo(sourceSets.test.get())

// Forge 1.20.1: the shared mixin config has no refmap (Fabric and NeoForge need none); here the
// annotation processor writes hopline.refmap.json and the jar carries it (see processResources,
// which points the shared config at it). The forge-only config (AuthFreezeMixin) names it directly.
mixin {
    add(sourceSets.main.get(), "${sc.properties["mod.id"]}.refmap.json")
    config("${sc.properties["mod.id"]}.mixins.json")
    config("${sc.properties["mod.id"]}.forge.mixins.json")
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava
    toolchain {
        languageVersion = JavaLanguageVersion.of(toolchainJava)
    }
}

kotlin {
    jvmToolchain(toolchainJava)
    compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(requiredJava.toString())
}

tasks {
    test {
        useJUnitPlatform()
        // Unit tests never reach the public relays; RelayLiveTest builds its clients itself and
        // only runs with HOPLINE_LIVE_RELAY=1.
        systemProperty("hopline.relays", "off")
    }

    processResources {
        // Root certificates early Java 8 updates lack (see dev.hopline.compat.java8.Tls)
        if (sc.current.parsed >= "1.17") exclude("assets/hopline/certs/**")
        // Minecraft's pack format differs per version; pack.mcmeta gets this JSON fragment (see stonecutter.properties.toml).
        fun packTuple(value: String): List<Int> = value.split('.').map(String::toInt)
        fun packCompare(a: List<Int>, b: List<Int>): Int {
            for (i in 0 until maxOf(a.size, b.size)) {
                val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
                if (diff != 0) return diff
            }
            return 0
        }
        val packResource = sc.properties["mod.pack_resource"].toString()
        val packResourceTuple = packTuple(packResource)
        val packDataTuple = packTuple(sc.properties["mod.pack_data"].toString())
        val (packLower, packUpper) = if (packCompare(packResourceTuple, packDataTuple) <= 0) packResourceTuple to packDataTuple
            else packDataTuple to packResourceTuple
        val packFields = if (sc.current.parsed >= "1.21.9") {
            "\"min_format\": [${packLower.joinToString(", ")}], \"max_format\": [${packUpper.joinToString(", ")}]"
        } else {
            "\"pack_format\": $packResource, \"supported_formats\": [${packLower.joinToString(", ")}, ${packUpper.joinToString(", ")}]"
        }
        val props = mapOf(
            "mod_id" to sc.properties["mod.id"],
            "mod_name" to sc.properties["mod.name"],
            "version" to sc.properties["mod.version"],
            "description" to sc.properties["mod.description"],
            "mod_author" to sc.properties["mod.author"],
            "license" to sc.properties["mod.license"],
            "credits" to "",
            "forge_range" to sc.properties["mod.forge_range"],
            "kotlin_dependency" to if (bundlesKotlin) "" else """
                |[[dependencies.${sc.properties["mod.id"]}]]
                |modId = "kotlinforforge"
                |mandatory = true
                |versionRange = "[4.13,)"
                |ordering = "NONE"
                |side = "BOTH"
            """.trimMargin(),
            "minecraft_version_range" to sc.properties["mod.mc_compat"],
            "mixin_java" to "JAVA_${requiredJava.majorVersion}",
            "pack_fields" to packFields,
        )
        inputs.properties(props)
        filesMatching(listOf("META-INF/mods.toml", "*.mixins.json", "pack.mcmeta")) { expand(props) }
        // SRG at runtime: point the shared mixin config at the refmap the annotation processor writes.
        filesMatching("hopline.mixins.json") {
            filter { line ->
                line.replace(
                    "\"required\": true,",
                    "\"required\": true,\n  \"refmap\": \"${sc.properties["mod.id"]}.refmap.json\",",
                )
            }
        }
        exclude("fabric.mod.json", "hopline.fabric.mixins.json", "META-INF/neoforge.mods.toml", "hopline.neoforge.mixins.json")
    }

    // Forge discovers the mixin configs through the jar manifest; the reobfuscated jar copies it.
    jar {
        manifest.attributes["MixinConfigs"] = "${sc.properties["mod.id"]}.mixins.json,${sc.properties["mod.id"]}.forge.mixins.json"
    }

    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }
    if (requiredJava == JavaVersion.VERSION_16) {
        named<net.neoforged.nfrtgradle.CreateMinecraftArtifacts>("createMinecraftArtifacts") {
            toolsJavaExecutable = project.javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(toolchainJava) }
                .map { it.executablePath.asFile.absolutePath }
        }
    }

    withType<Jar> {
        from(rootProject.file("LICENSE")) { rename { "${it}_Hopline" } }
        from(rootProject.file("NOTICE.md")) { rename { "NOTICE_Hopline.md" } }
        from(rootProject.file("licenses/GPL-3.0.txt")) { rename { "GPL-3.0_Hopline.txt" } }
        from(rootProject.file("THIRD_PARTY_NOTICES.md")) { rename { "THIRD_PARTY_NOTICES_Hopline.md" } }
    }

    // The `jar` task produces the dev (mojmap) jar into build/devlibs; `reobfJar` produces the
    // final SRG jar into build/libs. Ship the reobfuscated one.
    val reobfJar = named("reobfJar", Jar::class)

    // Versions without a usable Kotlin for Forge: the SRG jar plus the relocated Kotlin classes it uses.
    val shadedJar = register<ShadowJar>("shadedJar") {
        group = "build"
        description = "Adds the relocated Kotlin standard library to the reobfuscated jar"
        configurations = listOf(shade)
        // No META-INF/versions is kept, and Forge refuses to start with the attribute but not the folder.
        addMultiReleaseAttribute = false
        from(reobfJar.map { zipTree(it.archiveFile) })
        manifest.attributes["MixinConfigs"] = "${sc.properties["mod.id"]}.mixins.json,${sc.properties["mod.id"]}.forge.mixins.json"
        relocate("kotlin", "dev.hopline.shadow.kotlin")
        exclude("META-INF/*.kotlin_module", "META-INF/versions/**", "META-INF/maven/**", "**/*.kotlin_builtins", "META-INF/MANIFEST.MF")
    }
    if (bundlesKotlin) {
        assemble { dependsOn(shadedJar) }
        // Without Kotlin it does not run: keep it away from the jar to ship.
        reobfJar { destinationDirectory = layout.buildDirectory.dir("reobf") }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds the mod jar and copies it to build/libs/{mod version}/"
        from((if (bundlesKotlin) shadedJar else reobfJar).flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/${sc.properties["mod.version"]}"))
    }
}

// Publishing to Modrinth and CurseForge: `./gradlew publishMods` (tokens come from the environment).
publishMods {
    file = tasks.named(if (bundlesKotlin) "shadedJar" else "reobfJar", Jar::class).flatMap { it.archiveFile }
    displayName = "Hopline ${sc.properties["mod.version"]} (Forge ${sc.current.version})"
    version = "${sc.properties["mod.version"]}+${sc.current.version}-forge"
    changelog = providers.environmentVariable("CHANGELOG").orElse("See https://github.com/Gnevoo/hopline/releases")
    type = STABLE
    modLoaders.add("forge")
    dryRun = providers.environmentVariable("MODRINTH_TOKEN").orNull == null ||
        sc.properties["publish.modrinth"].isBlank()

    val mcReleases = sc.properties.rawOrNull("mod", "mc_releases")?.asList().orEmpty().map { it.toString() }

    modrinth {
        accessToken = providers.environmentVariable("MODRINTH_TOKEN")
        projectId = sc.properties["publish.modrinth"]
        minecraftVersions.addAll(mcReleases)
        if (!bundlesKotlin) requires("kotlin-for-forge")
    }
    curseforge {
        accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
        projectId = sc.properties["publish.curseforge"]
        minecraftVersions.addAll(mcReleases)
        javaVersions.add(requiredJava)
        clientRequired = true
        serverRequired = false
        if (!bundlesKotlin) requires("kotlin-for-forge")
    }
}

// Maven artifacts, one per Minecraft version and loader: dev.hopline:hopline-forge-<mc>:<version>.
// Mods built on Hopline (PermaLAN) compile against them; MDG Legacy replaces the published jar with
// the SRG-reobfuscated one automatically. `./gradlew publishToMavenLocal` for local development;
// `./gradlew publish` also writes a file repository to build/repo (the root build directory).
publishing {
    publications {
        register<MavenPublication>("mod") {
            groupId = sc.properties["mod.group"]
            artifactId = base.archivesName.get()
            version = sc.properties["mod.version"]
            from(components["java"])
        }
    }
    repositories {
        maven(rootProject.layout.buildDirectory.dir("repo")) { name = "buildRepo" }
    }
}

apply(from = rootProject.file("gradle/release-files.gradle"))
