// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

/** Mods that need no comparing between players, by id, on any loader. */
object KnownMods {
    /** Never offered nor replaced by a mod list: they update on their own terms. */
    val OWN = setOf("hopline", "hopline_steam", "permalan")

    /** Client-side mods that do not say so to the loader. */
    val CLIENT_ONLY = setOf(
        // Network/performance mods that are optional on each side (never required by the world).
        "krypton",
        "sodium", "iris", "embeddium", "oculus", "rubidium", "modmenu",
        "xaerominimap", "xaerominimapfair", "xaeroworldmap", "xaerolib", "journeymap",
        "betterf3", "entityculling", "immediatelyfast", "lambdynlights",
        "dynamiclights", "continuity", "indium", "reeses-sodium-options",
        "sodium-extra", "controlling", "mousetweaks", "appleskin", "jade",
        "wthit", "emi", "jei", "rei", "roughlyenoughitems", "skinlayers3d",
        "notenoughanimations", "fpsreducer", "cullleaves", "zoomify",
        "ok_zoomer", "shulkerboxtooltip", "inventoryprofilesnext",
        "itemscroller", "tweakeroo", "minihud", "litematica", "malilib",
        "worldedit-cui", "replaymod", "voicechat",
        // Menu mods (their packets are optional; a guest without them can still join).
        "dreamsmenu",
        // B56: more client-side mods that declare "*" (maps, rendering, HUD, sound, config UIs).
        "voxelmap", "xaeroplus", "bobby", "distanthorizons", "nvidium", "moreculling",
        "entity_texture_features", "entity_model_features", "cit-resewn", "chat_heads",
        "betterpingdisplay", "fallingleaves", "soundphysics", "sound_physics_remastered",
        "ambientsounds", "presencefootsteps", "dynamic_fps", "dynamicfps", "modernfix",
        "ferritecore", "lithium", "c2me", "starlight", "fabricskyboxes", "puzzle",
        "yet_another_config_lib_v3", "cloth-config", "cloth_config", "catalogue", "configured",
    )

    /**
     * Libraries and performance or fix mods that add no blocks, items or world generation. Do NOT add a "library" that
     * has content of its own (moonlight, sophisticatedcore, bclib, ftblibrary, lithostitched, patchouli, trinkets/curios…).
     */
    val LIBRARIES = setOf(
        // Loader APIs and language providers
        "fabric-api", "fabric", "fabric_api", "quilted_fabric_api", "qsl", "connectormod", "connectorextras",
        "fabric-language-kotlin", "kotlinforforge", "fabric-language-scala", "scalable-cats-force",
        "forgeconfigapiport", "forgeconfigapi", "cardinal-components", "mixinextras", "mixinsquared",
        // Libraries
        "architectury", "athena", "balm", "biolith", "bookshelf", "cerbons_api", "cicada", "collective",
        "configurable", "configureddefaults", "corgilib", "coroutil", "creativecore", "cristellib", "cupboard",
        "anvianslib", "deimos", "everlastingutils", "fusion", "fzzy_config", "geckolib", "glitchcore", "iceberg",
        "ichunutil", "jamlib", "kiwi", "konkrete", "libjf", "libz", "melody", "midnightlib", "monolib", "mossylib",
        "mru", "necronomicon", "octolib", "os_cobblemon_library", "owo", "pandalib", "placeholder-api",
        "playeranimator", "pneumonocore", "prickle", "puzzleslib", "rctapi", "resourcefulconfig", "resourcefullib",
        "sodiumoptionsapi", "supermartijn642configlib", "supermartijn642corelib", "tcdcommons", "tim_core", "tlib",
        "toadlib", "txnilib", "wunderlib", "yungsapi",
        // Performance, fixes and diagnostics
        "alternate-current", "chunksending", "connectivity", "crash_assistant", "debugify", "fastasyncworldsave",
        "faster-random", "lmft", "logbegone", "memorysettings", "mixintrace", "neruina", "netherportalfix",
        "nochatreports", "noisium", "notenoughcrashes", "packanalytics", "scalablelux", "smoothchunk", "spark",
        "stackdeobfuscator",
        // Minecraft 1.7.10
        "unimixins", "unimixins-mixin", "unimixins-compat", "mixingasm", "spongemixins", "mixinbooterlegacy", "gtnhmixins",
        "angelica", "archaicfix", "bugtorch", "fastcraft", "hodgepodge",
        "lwjgl3ify", "optimizationsandtweaks", "falsetweaks", "neodymium",
        // Minecraft 1.12.2
        "mixinbooter", "configanytime", "fermiumbooter", "forgelin", "forgelin_continuous", "foamfix", "foamfixcore",
        "loliasm", "phosphor-lighting", "universaltweaks", "vintagefix",
    )
}
