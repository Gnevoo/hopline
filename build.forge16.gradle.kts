plugins {
    // Only for the source sets Stonecutter generates; the compiling happens in the forge-1.16 build
    java
}

// Forge 1.16.5: ModDevGradle starts at 1.17 and Architectury Loom cannot share a build with Fabric
// Loom, so this project generates the sources and hands them to the separate build in forge-1.16.
version = sc.properties["mod.version"]

fun nested(name: String, vararg nestedTasks: String) = tasks.register<GradleBuild>(name) {
    dependsOn("stonecutterGenerate")
    setDir(rootProject.file("forge-1.16"))
    setTasks(nestedTasks.toList())
    startParameter.projectProperties = mapOf(
        "hopline.sources" to layout.buildDirectory.dir("generated/stonecutter").get().asFile.path,
        "hopline.build" to layout.buildDirectory.dir("forge").get().asFile.path,
        "hopline.mod_version" to sc.properties["mod.version"].toString(),
        "hopline.forge" to sc.properties["deps.forge"].toString(),
        "hopline.res.mod_id" to sc.properties["mod.id"].toString(),
        "hopline.res.mod_name" to sc.properties["mod.name"].toString(),
        "hopline.res.version" to sc.properties["mod.version"].toString(),
        "hopline.res.description" to sc.properties["mod.description"].toString(),
        "hopline.res.mod_author" to sc.properties["mod.author"].toString(),
        "hopline.res.license" to sc.properties["mod.license"].toString(),
        "hopline.res.forge_range" to sc.properties["mod.forge_range"].toString(),
        "hopline.res.minecraft_version_range" to sc.properties["mod.mc_compat"].toString(),
        "hopline.res.mixin_java" to "JAVA_8",
        "hopline.res.pack_fields" to "\"pack_format\": ${sc.properties["mod.pack_resource"]}",
    )
}

val forgeJar = nested("forgeJar", "remapJar")
val forgeTest = nested("forgeTest", "test")

tasks {
    // Nothing is compiled here.
    listOf(compileJava, compileTestJava, processResources, processTestResources, jar, test).forEach { it { enabled = false } }

    val copyJar = register<Copy>("copyJar") {
        dependsOn(forgeJar)
        from(layout.buildDirectory.file("forge/libs/hopline-forge-1.16.5-${sc.properties["mod.version"]}.jar"))
        into(layout.buildDirectory.dir("libs"))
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
