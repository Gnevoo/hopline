import dev.hopline.mods.apply.ModChangeHelper;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Base64;
import java.util.Random;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Changes jars that a Java process has open, from its own shutdown hook, as the game does. */
public final class WindowsCheck {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { game(Paths.get(args[0])); return; }
        for (boolean fails : new boolean[] {false, true}) {
            Path root = Files.createTempDirectory("hopline-w\u00f6rld");
            Path mods = Files.createDirectories(root.resolve("mods"));
            byte[] bigOld = jar(mods.resolve("big-1.jar"), 5_000_000, 1), smallOld = jar(mods.resolve("small-1.jar"), 1_000, 2);
            byte[] bigNew = jar(root.resolve("big-2"), 1_000_000, 3), smallNew = jar(root.resolve("small-2"), 6_000_000, 4);
            byte[] added = jar(root.resolve("added"), 1_000, 5);
            Files.copy(mods.resolve("big-1.jar"), root.resolve("big-copy"));
            Files.copy(mods.resolve("small-1.jar"), root.resolve("small-copy"));
            if (fails) Files.delete(root.resolve("small-2"));
            Files.write(root.resolve(ModChangeHelper.PENDING), Arrays.asList(ModChangeHelper.HEADER,
                line(root.resolve("added"), mods.resolve("added.jar")),
                line(root.resolve("big-2"), mods.resolve("big-1.jar"), root.resolve("big-copy")),
                line(root.resolve("small-2"), mods.resolve("small-1.jar"), root.resolve("small-copy"))), StandardCharsets.UTF_8);
            Process game = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp",
                System.getProperty("java.class.path"), "WindowsCheck", root.toString()).inheritIO().start();
            check(game.waitFor() == 0, "the game closed well");
            String result = new String(Files.readAllBytes(root.resolve(ModChangeHelper.RESULT)), StandardCharsets.UTF_8);
            System.out.println("fails=" + fails + " result: " + result);
            check(result.equals(ModChangeHelper.OK) != fails, "result");
            same(mods.resolve("big-1.jar"), fails ? bigOld : bigNew);
            same(mods.resolve("small-1.jar"), fails ? smallOld : smallNew);
            check(Files.exists(mods.resolve("added.jar")) != fails, "the added mod");
            if (!fails) same(mods.resolve("added.jar"), added);
        }
        System.out.println("All good on " + System.getProperty("os.name") + ", Java " + System.getProperty("java.version"));
    }

    private static Object[] open;

    private static void game(Path root) throws Exception {
        Path big = root.resolve("mods/big-1.jar"), small = root.resolve("mods/small-1.jar");
        URLClassLoader loader = new URLClassLoader(new URL[] {big.toUri().toURL(), small.toUri().toURL()}, null);
        InputStream entry = loader.getResourceAsStream("data");
        entry.read();
        FileSystem zip = FileSystems.newFileSystem(big, (ClassLoader) null);
        open = new Object[] {new JarFile(big.toFile()), new JarFile(small.toFile()), loader, entry, zip};
        boolean locked = false;
        try { Files.delete(big); } catch (java.io.IOException e) { locked = true; }
        check(locked, "the open jar cannot be deleted");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { ModChangeHelper.run(root); } catch (Exception e) { e.printStackTrace(); }
        }));
    }

    private static String line(Path... paths) {
        StringBuilder line = new StringBuilder();
        for (Path path : paths) line.append(line.length() == 0 ? "" : "\t")
            .append(Base64.getEncoder().encodeToString(path.toString().getBytes(StandardCharsets.UTF_8)));
        return line.toString();
    }

    private static byte[] jar(Path path, int size, int seed) throws Exception {
        byte[] data = new byte[size];
        new Random(seed).nextBytes(data);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
            zip.putNextEntry(new ZipEntry("data"));
            zip.write(data);
        }
        return Files.readAllBytes(path);
    }

    private static void same(Path path, byte[] contents) throws Exception {
        check(Arrays.equals(Files.readAllBytes(path), contents), "contents of " + path);
        try (JarFile jar = new JarFile(path.toFile())) { check(jar.getEntry("data") != null, "readable " + path); }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("Wrong: " + what);
    }
}
