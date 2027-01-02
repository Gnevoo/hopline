// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import cpw.mods.fml.common.Loader;
import dev.hopline.Hopline;
import dev.hopline.client.HoplineClient;
import dev.hopline.mixin.HoplineDisconnectedScreenAccessor;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraftforge.client.ClientCommandHandler;

import java.util.stream.Collectors;

/** All that Hopline starts, apart from {@link HoplineForge} because a dedicated server lacks the classes it needs. */
final class HoplineForgeClient {
    private HoplineForgeClient() {}

    static void start() {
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
}
