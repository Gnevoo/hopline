// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

/**
 * Loads all of Hopline's classes at startup on Forge 1.19.2 and older.
 *
 * <p>Forge reads mod classes from the jar through a file channel, and Java closes such a channel when
 * a thread is interrupted while reading it. Newer Forge guards against that; these versions do not:
 * a Hopline thread interrupted (closing a world, say) just as it loaded a class left the whole jar
 * unreadable, and the next new class crashed the game with NoClassDefFoundError. Once everything is
 * loaded, those threads never touch the jar.
 */
final class ClassPreload {
    private ClassPreload() {}

    //? if <1.20 {
    /*static void start() {
        Thread thread = new Thread(ClassPreload::run, "Hopline-preload");
        thread.setDaemon(true);
        thread.start();
    }

    private static void run() {
        long start = System.nanoTime();
        int loaded = 0;
        int failed = 0;
        java.nio.file.Path jar = net.minecraftforge.fml.ModList.get().getModFileById(dev.hopline.Hopline.MOD_ID).getFile().getFilePath();
        if (!java.nio.file.Files.isRegularFile(jar)) return; // development: loose classes
        ClassLoader loader = ClassPreload.class.getClassLoader();
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(jar.toFile())) {
            for (java.util.Enumeration<? extends java.util.zip.ZipEntry> e = zip.entries(); e.hasMoreElements();) {
                String name = e.nextElement().getName();
                // Mixins are applied to Minecraft's classes and may not be loaded themselves
                if (!name.startsWith("dev/hopline/") || !name.endsWith(".class") || name.contains("/mixin/")) continue;
                try {
                    Class.forName(name.substring(0, name.length() - ".class".length()).replace('/', '.'), false, loader);
                    loaded++;
                } catch (Throwable t) {
                    failed++; // a class for an optional mod that is not installed
                    dev.hopline.Hopline.LOG.debug("Preload: {} not loaded: {}", name, t.toString());
                }
            }
        } catch (java.io.IOException ex) {
            dev.hopline.Hopline.LOG.warn("Could not preload Hopline's classes: {}", ex.toString());
        }
        dev.hopline.Hopline.LOG.info("Preloaded {} classes in {} ms ({} not loaded)", loaded, (System.nanoTime() - start) / 1_000_000, failed);
    }
    *///?}
}
