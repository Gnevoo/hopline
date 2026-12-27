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
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(Hopline.MOD_ID)
public class HoplineForge {
    public HoplineForge() {
        // Hopline is a client-side mod (the world is hosted by an integrated server): on a
        // dedicated server it stays inert.
        if (FMLEnvironment.dist != Dist.CLIENT) return;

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
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> {
            dev.hopline.commands.PingCommand.INSTANCE.register(event.getDispatcher());
            dev.hopline.skins.SkinCommand.INSTANCE.register(event.getDispatcher());
        });
    }

    //? if <1.18 {
    /*// Forge has no client commands before 1.18: /hopline is read from what the player sends.
    private void onClientChat(ClientChatEvent event) {
        String[] words = event.getOriginalMessage().trim().split("\\s+");
        if (!words[0].equals("/hopline")) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        mc.gui.getChat().addRecentChat(event.getOriginalMessage());
        if (words.length == 2 && words[1].equals("invite")) {
            HoplineClient.openNextTick(() -> HoplineClient.invite(mc));
        } else if (words.length == 2 && words[1].equals("settings")) {
            HoplineClient.openNextTick(() -> HoplineSettings.open(null));
        } else if (words.length == 4 && words[1].equals("hint") && words[2].equals("off")) {
            dev.hopline.client.RouteHints.turnOff(mc, words[3]);
        } else {
            dev.hopline.compat.Compat.chatMessage(mc, net.minecraft.network.chat.Component.nullToEmpty("/hopline invite | settings | hint off <type>"));
        }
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
