// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.fabric;

import dev.hopline.mods.InstalledJar;
import dev.hopline.mods.InstalledMods;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModEnvironment;
import net.fabricmc.loader.api.metadata.ModOrigin;

final class HoplineFabricMods {
    private HoplineFabricMods() {}

    static void register() {
        InstalledMods.INSTANCE.setLoader("fabric");
        InstalledMods.provider = HoplineFabricMods::jars;
        String folder = System.getProperty("fabric.modsFolder");
        if (folder != null) InstalledMods.folder = () -> Paths.get(folder);
    }

    /** Mods inside another mod's jar have no file of their own. */
    private static List<InstalledJar> jars() {
        return FabricLoader.getInstance().getAllMods().stream()
            .filter(mod -> mod.getOrigin().getKind() == ModOrigin.Kind.PATH && mod.getOrigin().getPaths().size() == 1)
            .map(HoplineFabricMods::jar)
            .collect(Collectors.toList());
    }

    private static InstalledJar jar(ModContainer mod) {
        return new InstalledJar(
            Collections.singletonList(mod.getMetadata().getId()), mod.getMetadata().getName(),
            mod.getMetadata().getVersion().getFriendlyString(), mod.getOrigin().getPaths().get(0),
            mod.getMetadata().getEnvironment() == ModEnvironment.CLIENT);
    }
}
