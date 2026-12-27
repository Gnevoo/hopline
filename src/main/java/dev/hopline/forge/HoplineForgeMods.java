// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.mods.InstalledJar;
import dev.hopline.mods.InstalledMods;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraftforge.fml.ModList;
//? if >=1.17 {
import net.minecraftforge.forgespi.language.IModInfo;
//?} else
/*import net.minecraftforge.fml.loading.moddiscovery.ModInfo;*/

final class HoplineForgeMods {
    private HoplineForgeMods() {}

    static void register() {
        InstalledMods.INSTANCE.setLoader("forge");
        InstalledMods.provider = HoplineForgeMods::jars;
    }

    private static List<InstalledJar> jars() {
        return ModList.get().getMods().stream()
            .filter(mod -> mod.getOwningFile() != null) // Minecraft itself, on 1.13.2
            .collect(Collectors.groupingBy(mod -> mod.getOwningFile().getFile().getFilePath()))
            .entrySet().stream()
            .map(jar -> new InstalledJar(
                jar.getValue().stream().map(mod -> mod.getModId()).collect(Collectors.toList()),
                jar.getValue().get(0).getDisplayName(), jar.getValue().get(0).getVersion().toString(), jar.getKey(),
                jar.getValue().stream().allMatch(HoplineForgeMods::clientOnly)))
            .collect(Collectors.toList());
    }

    /** The mod says that only one side needs it. */
    //? if >=1.17 {
    private static boolean clientOnly(IModInfo mod) {
    //?} else
    /*private static boolean clientOnly(ModInfo mod) {*/
        try {
            //? if <1.17 {
            /*// It is not in mods.toml yet: the mod registers it with this fixed text.
            return ModList.get().getModContainerById(mod.getModId())
                .flatMap(c -> c.getCustomExtension(net.minecraftforge.fml.ExtensionPoint.DISPLAYTEST))
                .map(test -> net.minecraftforge.fml.network.FMLNetworkConstants.IGNORESERVERONLY.equals(test.getLeft().get()))
                .orElse(false);
            *///?} else {
            return mod.getConfig().getConfigElement("displayTest")
                .map(String::valueOf)
                .map(test -> test.equals("IGNORE_ALL_VERSION") || test.equals("IGNORE_SERVER_VERSION"))
                .orElse(false);
            //?}
        } catch (RuntimeException e) {
            return false;
        }
    }
}
