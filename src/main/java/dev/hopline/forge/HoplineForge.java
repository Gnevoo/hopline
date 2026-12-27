// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.Hopline;

import dev.hopline.client.HoplineClient;
import dev.hopline.client.settings.HoplineSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
//? if >=1.18 {
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
//?} else
/*import net.minecraftforge.client.event.ClientChatEvent;*/
import net.minecraftforge.common.MinecraftForge;
//? if >=1.16 {
import net.minecraftforge.event.RegisterCommandsEvent;
//?} else
/*import net.minecraftforge.fml.event.server.FMLServerStartingEvent;*/
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(Hopline.MOD_ID)
public class HoplineForge {
    public HoplineForge() {
        // Hopline is a client-side mod (the world is hosted by an integrated server): on a
        // dedicated server it stays inert.
        if (FMLEnvironment.dist != Dist.CLIENT) return;

        //? if <1.15 {
        /*// Forge has no Mixin of its own here, and mods.toml cannot ask for MixinBootstrap: it is not a mod to Forge.
        if (!dev.hopline.mixin.ScreenAccessor.class.isAssignableFrom(net.minecraft.client.gui.screens.Screen.class)) {
            throw new IllegalStateException("Hopline needs MixinBootstrap: get it at modrinth.com/mod/mixinbootstrap and put it in the mods folder too");
        }
        *///?}
        Hopline.setModList(() -> ModList.get().getMods().stream()
            .map(mod -> mod.getModId() + "@" + mod.getVersion())
            .collect(java.util.stream.Collectors.toList()));
        Hopline.init("forge");
        HoplineForgeMods.register();
        //? if <1.20
        /*ClassPreload.start();*/
        HoplineForgeAuth.register();
        HoplineClient.init();
        //? if >=1.18 {
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        //?} else
        /*MinecraftForge.EVENT_BUS.addListener(this::onClientChat);*/
        //? if >=1.16 {
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> registerCommands(event.getDispatcher()));
        //?} else
        /*MinecraftForge.EVENT_BUS.addListener((FMLServerStartingEvent event) -> registerCommands(event.getCommandDispatcher()));*/
    }

    private static void registerCommands(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
        dev.hopline.commands.PingCommand.INSTANCE.register(dispatcher);
        dev.hopline.skins.SkinCommand.INSTANCE.register(dispatcher);
    }

    //? if <1.18 {
    /*// Forge has no client commands before 1.18: /hopline is read from what the player sends.
    private void onClientChat(ClientChatEvent event) {
        if (!dev.hopline.client.TypedCommands.run(event.getOriginalMessage())) return;
        event.setCanceled(true);
        Minecraft.getInstance().gui.getChat().addRecentChat(event.getOriginalMessage());
    }
    *///?}

    //? if >=1.18 {
    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("hopline")
                .then(Commands.literal("invite").executes(ctx -> {
                    // After the chat screen has closed, or it would close the invite screen.
                    Minecraft mc = Minecraft.getInstance();
                    HoplineClient.openNextTick(() -> HoplineClient.invite(mc));
                    return 1;
                }))
                .then(Commands.literal("settings").executes(ctx -> {
                    // After the chat screen has closed, or it would close the settings screen.
                    HoplineClient.openNextTick(() -> HoplineSettings.open(null));
                    return 1;
                }))
                .then(Commands.literal("hint").then(Commands.literal("off").then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx -> {
                    dev.hopline.client.RouteHints.turnOff(Minecraft.getInstance(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "type"));
                    return 1;
                }))))
        );
    }
    //?}
}
