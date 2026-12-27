// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.neoforge;

import dev.hopline.mods.InstalledJar;
import dev.hopline.mods.InstalledMods;
import java.util.List;
import java.util.stream.Collectors;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

final class HoplineNeoForgeMods {
    private HoplineNeoForgeMods() {}

    static void register() {
        InstalledMods.INSTANCE.setLoader("neoforge");
        InstalledMods.provider = HoplineNeoForgeMods::jars;
    }

    private static List<InstalledJar> jars() {
        return ModList.get().getMods().stream()
            .collect(Collectors.groupingBy(mod -> mod.getOwningFile().getFile().getFilePath()))
            .entrySet().stream()
            .map(jar -> new InstalledJar(
                jar.getValue().stream().map(mod -> mod.getModId()).collect(Collectors.toList()),
                jar.getValue().get(0).getDisplayName(), jar.getValue().get(0).getVersion().toString(), jar.getKey(),
                jar.getValue().stream().allMatch(HoplineNeoForgeMods::clientOnly)))
            .collect(Collectors.toList());
    }

    /** The mod says that only one side needs it. */
    private static boolean clientOnly(IModInfo mod) {
        try {
            return mod.getConfig().getConfigElement("displayTest")
                .map(String::valueOf)
                .map(test -> test.equals("IGNORE_ALL_VERSION") || test.equals("IGNORE_SERVER_VERSION"))
                .orElse(false);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
