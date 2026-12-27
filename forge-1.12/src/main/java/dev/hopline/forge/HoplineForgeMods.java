// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.mods.InstalledJar;
import dev.hopline.mods.InstalledMods;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ModContainer;

import java.util.List;
import java.util.stream.Collectors;

final class HoplineForgeMods {
    private HoplineForgeMods() {}

    static void register() {
        InstalledMods.INSTANCE.setLoader("forge");
        InstalledMods.provider = HoplineForgeMods::jars;
    }

    private static List<InstalledJar> jars() {
        // Forge unpacks the mods inside another mod's jar into memory_repo: they come and go with it.
        return Loader.instance().getActiveModList().stream()
            .filter(mod -> mod.getSource() != null && mod.getSource().isFile() && !mod.getSource().getPath().contains("memory_repo"))
            .collect(Collectors.groupingBy(ModContainer::getSource))
            .entrySet().stream()
            .map(jar -> new InstalledJar(
                jar.getValue().stream().map(ModContainer::getModId).collect(Collectors.toList()),
                jar.getValue().get(0).getName(), jar.getValue().get(0).getVersion(), jar.getKey().toPath(),
                jar.getValue().stream().allMatch(HoplineForgeMods::clientOnly)))
            .collect(Collectors.toList());
    }

    /** The mod says that only one side needs it. */
    private static boolean clientOnly(ModContainer mod) {
        Mod about = mod.getMod() == null ? null : mod.getMod().getClass().getAnnotation(Mod.class);
        return about != null && (about.clientSideOnly() || about.acceptableRemoteVersions().equals("*"));
    }
}
