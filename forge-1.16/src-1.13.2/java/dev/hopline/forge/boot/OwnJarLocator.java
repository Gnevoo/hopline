// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge.boot;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileLocator;
import net.minecraftforge.fml.loading.moddiscovery.ModFile;

/** Forge does not look for mods in jars that have a transformation service, as this one: this finds it. */
public final class OwnJarLocator extends AbstractJarFileLocator {
    @Override public List<ModFile> scanMods() {
        try {
            Path jar = Paths.get(MixinBoot.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            ModFile mod = new ModFile(jar, this);
            modJars.put(mod, createFileSystem(mod));
            return Collections.singletonList(mod);
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public String name() { return "hopline"; }
    @Override public void initArguments(Map<String, ?> arguments) {}
}
