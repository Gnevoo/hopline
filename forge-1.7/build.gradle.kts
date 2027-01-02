import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar
import groovy.json.JsonSlurper
import java.util.jar.JarFile
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.gtnewhorizons.retrofuturagradle") version "2.0.10"
    alias(libs.plugins.kotlin.jvm)
    // Only its ShadowJar task class is used
    alias(libs.plugins.shadow) apply false
}

apply(from = "../gradle/spanish.gradle.kts")

// Everything version-specific comes from the main build (build.forge7.gradle.kts).
fun fromMain(name: String): String = providers.gradleProperty("hopline.$name").get()
val generated = file(fromMain("sources"))

version = fromMain("mod_version")
base.archivesName = "hopline-forge-1.7.10"

val shade: Configuration by configurations.creating { isTransitive = false }
val mapped = layout.buildDirectory.dir("mapped")

minecraft {
    mcVersion = "1.7.10"
    mcpMappingChannel = "stable"
    mcpMappingVersion = "12"
}

repositories {
    exclusiveContent {
        forRepository { maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" } }
        filter { includeGroup("io.github.legacymoddingmc") }
    }
    exclusiveContent {
        forRepository { maven("https://libraries.minecraft.net") { name = "Mojang" } }
        filter {
            includeModule("com.mojang", "brigadier")
            includeModule("lzma", "lzma")
        }
    }
    mavenCentral()
    // Forge's Maven often answers 404 to the Scala it asks for: Maven Central has the same files
    withType<MavenArtifactRepository>().configureEach {
        if (url.host == "maven.minecraftforge.net") content {
            excludeGroupAndSubgroups("org.scala-lang")
            excludeGroupAndSubgroups("com.typesafe")
        }
    }
}

// Three Scala modules that Forge names by a group only its own Maven has
val scalaModules = setOf("scala-xml_2.11", "scala-parser-combinators_2.11", "scala-swing_2.11")
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.scala-lang" && requested.name in scalaModules) {
            useTarget("org.scala-lang.modules:${requested.name}:${requested.version}")
            because("Maven Central has them there")
        }
    }
}

dependencies {
    val mixin = modUtils.enableMixins("io.github.legacymoddingmc:unimixins:${fromMain("unimixins")}:dev", "hopline.refmap.json").toString()
    implementation(mixin) { isTransitive = false }
    annotationProcessor(mixin)
    // What the mixin processor needs and the game's own, older copies do not have
    annotationProcessor("org.ow2.asm:asm-debug-all:5.2")
    annotationProcessor("com.google.guava:guava:24.1.1-jre")
    annotationProcessor("com.google.code.gson:gson:2.8.6")

    // The jar carries relocated copies of what 1.7.10 and Java 8 lack, all but Kotlin and Brigadier trimmed to what is used.
    shade("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    shade(libs.bouncycastle)
    shade(libs.brigadier)
    compileOnly(libs.bouncycastle)
    implementation(libs.brigadier)

    testImplementation(libs.bouncycastle)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.kotlin.test.junit5)
}

/**
 * The shared sources with the names 1.7.10 has (names.txt). Files that exist in src/ replace the shared ones;
 * what only makes sense on newer versions is left out.
 */
val mapNames = tasks.register("mapNames") {
    val names = file("names.txt")
    val own = fileTree("src") { include("**/*.kt", "**/*.java") }
    val from = files(generated.resolve("main"), generated.resolve("test"))
    val out = mapped
    val ownRoot = file("src")
    val sources = generated
    inputs.file(names)
    inputs.files(own)
    inputs.files(from)
    outputs.dir(out)
    doLast {
        val table = names.readLines().filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line -> line.split('\t').let { it[0] to it[1] } }
            .sortedByDescending { it.first.length }
            .map { (modern, old) -> Regex(Regex.escape(modern) + "(?![A-Za-z0-9_])") to Regex.escapeReplacement(old) }
        val skipped = Regex("""dev/hopline/(mixin|fabric|forge|neoforge|voicechat|compat/legacy)/.*|.*/((RowList|HoplineConfirmScreen)\.kt|PlasmoVoice\w+\.(java|kt)|VoicePlayers\.kt)""")
        val replaced = own.files.map { it.relativeTo(ownRoot).invariantSeparatorsPath }.toSet()
        val target = out.get().asFile
        target.deleteRecursively()
        for (set in listOf("main", "test")) for (language in listOf("java", "kotlin")) {
            val root = sources.resolve("$set/$language")
            root.walkTopDown().filter { it.isFile }.forEach { source ->
                val path = source.relativeTo(root).invariantSeparatorsPath
                if (skipped.matches(path) || "$set/$language/$path" in replaced) return@forEach
                var text = source.readText()
                for ((modern, old) in table) text = text.replace(modern, old)
                text = text.replace("Minecraft.getInstance()", "Minecraft.getMinecraft()")
                    .replace(Regex("""(dev\.hopline\.mc\.)?Style\.EMPTY"""), "null")
                if (language == "kotlin") {
                    text = text.replaceFirst(Regex("(?m)^(package .*)$"), "$1\n\nimport dev.hopline.mc.*")
                }
                target.resolve("$set/$language/$path").apply { parentFile.mkdirs() }.writeText(text)
            }
        }
    }
}

/** 1.7.10 reads its texts from key=value files. */
val oldLanguages = tasks.register("oldLanguages") {
    val from = generated.resolve("main/resources/assets/hopline/lang")
    val out = layout.buildDirectory.dir("languages")
    inputs.dir(from)
    outputs.dir(out)
    doLast {
        for (file in from.listFiles().orEmpty().filter { it.extension == "json" }) {
            val texts = JsonSlurper().parse(file, "UTF-8") as Map<*, *>
            out.get().file("assets/hopline/lang/${file.nameWithoutExtension}.lang").asFile.apply { parentFile.mkdirs() }
                .writeText(texts.entries.joinToString("\n", postfix = "\n") { (key, text) -> "$key=${text.toString().replace("\n", " ")}" })
        }
    }
}

sourceSets {
    main {
        java.setSrcDirs(listOf("src/main/java", mapped.map { it.dir("main/java") }))
        resources.srcDir(oldLanguages)
    }
    test { java.setSrcDirs(emptyList<File>()) }
}
kotlin.sourceSets {
    main { kotlin.setSrcDirs(listOf("src/main/kotlin", "src/main/java", mapped.map { it.dir("main/kotlin") }, mapped.map { it.dir("main/java") })) }
    test { kotlin.setSrcDirs(listOf("src/test/kotlin", mapped.map { it.dir("test/kotlin") })) }
}

java { toolchain { languageVersion = JavaLanguageVersion.of(8) } }

kotlin {
    jvmToolchain(8)
    compilerOptions { jvmTarget = JvmTarget.JVM_1_8 }
}

tasks {
    // RetroFuturaGradle does not know that the Kotlin plugin also adds tasks to its source sets
    named("compileInjectedTagsKotlin") { dependsOn("injectTags") }
    named("compilePatchedMcKotlin") { dependsOn("decompressDecompiledSources") }
    named("compileMcLauncherKotlin") { dependsOn("createMcLauncherFiles") }
    compileKotlin { dependsOn(mapNames) }
    compileJava { dependsOn(mapNames) }
    compileTestKotlin { dependsOn(mapNames) }

    test {
        useJUnitPlatform()
        systemProperty("hopline.relays", "off")
    }

    processResources {
        val props = listOf("mod_id", "mod_name", "version", "description", "mod_author")
            .associateWith { providers.gradleProperty("hopline.res.$it").getOrElse("") }
        inputs.properties(props)
        filesMatching("mcmod.info") { expand(props) }
        from(generated.resolve("main/resources")) { include("assets/hopline/icon.png", "assets/hopline/certs/**") }
        // Its language files end in capitals (es_ES). After spanish.gradle.kts, which looks for es_es.
        doLast {
            for (file in destinationDir.resolve("assets/hopline/lang").listFiles().orEmpty()) {
                val (language, region) = file.nameWithoutExtension.split('_').takeIf { it.size == 2 } ?: continue
                check(file.renameTo(file.resolveSibling("${language}_${region.uppercase()}.lang"))) { "Could not rename $file" }
            }
        }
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
        // The tweak class makes UniMixins read the config
        manifest.attributes(
            "MixinConfigs" to "hopline.mixins.json",
            "TweakClass" to "org.spongepowered.asm.launch.MixinTweaker",
            "TweakOrder" to "0",
            "FMLCorePluginContainsFMLMod" to "true",
            "ForceLoadAsMod" to "true",
        )
        from(sourceSets.main.map { it.output })
        relocate("kotlin", "dev.hopline.shadow.kotlin")
        relocate("org.bouncycastle", "dev.hopline.shadow.bouncycastle")
        relocate("com.mojang.brigadier", "dev.hopline.shadow.brigadier")
        exclude(
            "META-INF/*.kotlin_module", "**/*.kotlin_builtins", "META-INF/versions/**", "META-INF/maven/**",
            "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/services/java.security.Provider", "org/bouncycastle/**/*.properties",
        )
        sourceSetsClassesDirs.from(sourceSets.main.map { it.output.classesDirs })
        // All of Kotlin and Brigadier: the mods built on Hopline use these copies, each a different part of them
        minimize {
            exclude(dependency("org.jetbrains.kotlin:kotlin-stdlib:.*"))
            exclude(dependency("com.mojang:brigadier:.*"))
        }
    }

    // What other mods compile against: the same classes with the usual names of the libraries (see DECISIONS.md)
    register<ReobfuscatedJar>("reobfApiJar") {
        val shipped = named<ReobfuscatedJar>("reobfJar").get()
        inputJar = jar.flatMap { it.archiveFile }
        mcVersion = shipped.mcVersion
        srg = shipped.srg
        fieldCsv = shipped.fieldCsv
        methodCsv = shipped.methodCsv
        exceptorCfg = shipped.exceptorCfg
        recompMcJar = shipped.recompMcJar
        extraSrgEntries = shipped.extraSrgEntries
        extraSrgFiles.from(shipped.extraSrgFiles)
        referenceClasspath.from(shipped.referenceClasspath)
        archiveClassifier = "api"
    }

    named<ReobfuscatedJar>("reobfJar") {
        inputJar = shadedJar.flatMap { it.archiveFile }
        doLast {
            // Without these the mod loads but none of its mixins do, and nobody says so
            JarFile(archiveFile.get().asFile).use { jar ->
                check(jar.manifest.mainAttributes.getValue("MixinConfigs") == "hopline.mixins.json") { "MixinConfigs is missing from the manifest" }
                checkNotNull(jar.manifest.mainAttributes.getValue("TweakClass")) { "TweakClass is missing from the manifest" }
                checkNotNull(jar.getEntry("hopline.refmap.json")) { "The refmap is missing" }
            }
        }
    }
}
