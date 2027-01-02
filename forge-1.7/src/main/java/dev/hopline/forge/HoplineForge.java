// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.Hopline;
import dev.hopline.client.HoplineClient;
import dev.hopline.commands.PingCommand;
import dev.hopline.mc.BrigadierCommand;
import dev.hopline.mixin.HoplineDisconnectedScreenAccessor;
import dev.hopline.skins.SkinCommand;
import kotlin.Unit;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraftforge.client.ClientCommandHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

import java.util.stream.Collectors;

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
        // Without its mixins Hopline would load, do nothing and never say so
        if (!HoplineDisconnectedScreenAccessor.class.isAssignableFrom(GuiDisconnected.class)) {
            throw new IllegalStateException("Hopline could not change the game: UniMixins did not load its mixins. Update UniMixins, or remove other mods that bundle an old Mixin.");
        }
        Hopline.setModList(() -> Loader.instance().getActiveModList().stream()
            .map(mod -> mod.getModId() + "@" + mod.getVersion())
            .collect(Collectors.toList()));
        Hopline.init("forge");
        HoplineForgeMods.register();
        HoplineForgeAuth.register();
        HoplineClient.init();
        ClientCommandHandler.instance.registerCommand(new HoplineCommand());
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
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
