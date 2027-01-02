// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import dev.hopline.Hopline;
import dev.hopline.commands.PingCommand;
import dev.hopline.mc.BrigadierCommand;
import dev.hopline.skins.SkinCommand;
import kotlin.Unit;

/** Forge 1.7.10 entry point. Players without Hopline can join its worlds, and it can join any server. */
@Mod(
    modid = Hopline.MOD_ID,
    name = "Hopline",
    useMetadata = true,
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:unimixins"
)
public class HoplineForge {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide().isClient()) HoplineForgeClient.start();
        else event.getModLog().info("Hopline does nothing on a dedicated server"); // 1.7.10 mods cannot say that they are for clients only
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        if (event.getServer().isDedicatedServer()) return;
        event.registerServerCommand(new BrigadierCommand("ping", dispatcher -> {
            PingCommand.INSTANCE.register(dispatcher);
            return Unit.INSTANCE;
        }));
        event.registerServerCommand(new BrigadierCommand("skin", dispatcher -> {
            SkinCommand.INSTANCE.register(dispatcher);
            return Unit.INSTANCE;
        }));
    }
}
