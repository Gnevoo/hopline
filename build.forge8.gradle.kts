plugins {
    // Only for the source sets Stonecutter generates; the compiling happens in the forge-1.12 build
    java
    kotlin("jvm")
    `maven-publish`
    id("me.modmuss50.mod-publish-plugin")
}

// Forge 1.8.9 to 1.11.2: this project generates the sources and hands them to the separate build in forge-1.8, which
// adapts them, with the ones of 1.12.2 (forge-1.12), to what each version has (see DECISIONS.md).
version = sc.properties["mod.version"]
val minecraft = sc.current.version

// One at a time: every nested build starts by building forge-1.8/buildSrc, and two at once write the same files.
abstract class OneAtATime : BuildService<BuildServiceParameters.None>
val oneAtATime = gradle.sharedServices.registerIfAbsent("forge-1.8", OneAtATime::class) { maxParallelUsages = 1 }

fun nested(name: String, vararg nestedTasks: String) = tasks.register<GradleBuild>(name) {
    // Both: the nested build reads the generated main and test sources from disk.
    dependsOn("stonecutterGenerate", "stonecutterGenerateTest")
    usesService(oneAtATime)
    setDir(rootProject.file("forge-1.8"))
    buildName = "forge-$minecraft-$name" // two builds of one folder need different names
    setTasks(nestedTasks.toList())
    // The versions share the folder: with one build history, each would delete the classes of the previous one
    startParameter.projectCacheDir = layout.buildDirectory.dir("forge-gradle").get().asFile
    startParameter.projectProperties = mapOf(
        "hopline.sources" to layout.buildDirectory.dir("generated/stonecutter").get().asFile.path,
        "hopline.mod_version" to sc.properties["mod.version"].toString(),
        "hopline.build" to layout.buildDirectory.dir("forge").get().asFile.path,
        "hopline.minecraft" to minecraft,
        "hopline.forge" to sc.properties["deps.forge"].toString(),
        "hopline.client" to sc.properties["deps.client"].toString(),
        "hopline.mcp" to sc.properties["deps.mcp"].toString(),
        "hopline.mixinbooter" to sc.properties["deps.mixinbooter"].toString(),
        "hopline.res.mod_id" to sc.properties["mod.id"].toString(),
        "hopline.res.mod_name" to sc.properties["mod.name"].toString(),
        "hopline.res.version" to sc.properties["mod.version"].toString(),
        "hopline.res.description" to sc.properties["mod.description"].toString(),
        "hopline.res.mod_author" to sc.properties["mod.author"].toString(),
        "hopline.res.license" to sc.properties["mod.license"].toString(),
    )
}

val forgeJar = nested("forgeJar", "reobfJar", "reobfApiJar")
val forgeTest = nested("forgeTest", "test")
forgeTest {
    mustRunAfter(forgeJar)
    val sources = layout.buildDirectory.dir("generated/stonecutter/test/kotlin")
    // Without sources the nested test task is skipped, which looks like a pass
    doFirst { check(!sources.get().asFileTree.isEmpty) { "The test sources were not generated" } }
}

tasks {
    // Nothing is compiled here.
    listOf(compileJava, compileTestJava, compileKotlin, compileTestKotlin, processResources, processTestResources, jar, test).forEach { it { enabled = false } }

    val copyJar = register<Copy>("copyJar") {
        dependsOn(forgeJar)
        from(layout.buildDirectory.file("forge/libs/hopline-forge-$minecraft-${sc.properties["mod.version"]}.jar"))
        into(layout.buildDirectory.dir("libs"))
        doLast { check(!outputs.files.asFileTree.isEmpty) { "The nested build left no jar" } }
    }
    assemble { dependsOn(copyJar) }
    check { dependsOn(forgeTest) }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds the mod jar and copies it to build/libs/{mod version}/"
        dependsOn(copyJar)
        from(layout.buildDirectory.dir("libs")) { include("*.jar") }
        into(rootProject.layout.buildDirectory.dir("libs/${sc.properties["mod.version"]}"))
    }
}

// Publishing to Modrinth and CurseForge: `./gradlew publishMods` (tokens come from the environment).
publishMods {
    file = layout.file(tasks.named<Copy>("copyJar").map { it.outputs.files.singleFile.resolve("hopline-forge-$minecraft-${sc.properties["mod.version"]}.jar") })
    displayName = "Hopline ${sc.properties["mod.version"]} (Forge $minecraft)"
    version = "${sc.properties["mod.version"]}+$minecraft-forge"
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
        // Not just any version: 12.8 does not start on these versions of Minecraft (see DECISIONS.md)
        requires {
            slug = "mixinbooter"
            version = sc.properties["deps.mixinbooter"]
        }
    }
    curseforge {
        accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
        projectId = sc.properties["publish.curseforge"]
        minecraftVersions.addAll(mcReleases)
        javaVersions.add(JavaVersion.VERSION_1_8)
        clientRequired = true
        serverRequired = false
        requires("mixin-booter")
    }
}

// Maven artifact, as in build.forge.gradle.kts: dev.hopline:hopline-forge-<minecraft>:<version>. It is not the jar
// to play with: Kotlin keeps its names there, so that mods built on Hopline can compile against it.
publishing {
    publications {
        register<MavenPublication>("mod") {
            groupId = sc.properties["mod.group"]
            artifactId = "hopline-forge-$minecraft"
            version = sc.properties["mod.version"]
            artifact(layout.buildDirectory.file("forge/libs/hopline-forge-$minecraft-${sc.properties["mod.version"]}-api.jar")) {
                classifier = ""
                extension = "jar"
                builtBy(forgeJar)
            }
        }
    }
    repositories {
        maven(rootProject.layout.buildDirectory.dir("repo")) { name = "buildRepo" }
    }
}

apply(from = rootProject.file("gradle/release-files.gradle"))
