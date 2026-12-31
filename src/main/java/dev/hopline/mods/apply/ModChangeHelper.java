// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods.apply;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/**
 * Moves mod files once the game is closed. The game does it itself while it closes, except on Windows, which locks the
 * jars of a running game: there this runs as a small Java process of its own, straight from Hopline's jar, so it must not
 * use anything outside the JDK nor other classes of Hopline.
 *
 * <p>The folder holds {@code pending.txt} (one "from[tab]to" per line, both Base64 of the UTF-8 path, after a header),
 * {@code game.lock} (locked by the game while it runs) and, afterwards, {@code result.txt}.
 */
public final class ModChangeHelper {
    public static final String PENDING = "pending.txt";
    public static final String RESULT = "result.txt";
    public static final String LOCK = "game.lock";
    public static final String HEADER = "hopline-mods 1";
    public static final String OK = "ok";

    private static final long GAME_EXIT_MILLIS = 10 * 60_000L;
    private static final long FILE_FREE_MILLIS = 30_000L;

    private ModChangeHelper() {}

    public static void main(String[] args) throws Exception {
        Path folder = Paths.get(args[0]);
        try (RandomAccessFile file = new RandomAccessFile(folder.resolve(LOCK).toFile(), "rw")) {
            FileLock lock = waitForGame(file);
            if (lock == null) return;
            // Held until the end: a game started meanwhile sees that its mods are being changed.
            run(folder, FILE_FREE_MILLIS);
        }
    }

    private static FileLock waitForGame(RandomAccessFile file) throws Exception {
        long end = System.nanoTime() + GAME_EXIT_MILLIS * 1_000_000L;
        while (System.nanoTime() < end) {
            FileLock lock = file.getChannel().tryLock();
            if (lock != null) return lock;
            Thread.sleep(200);
        }
        return null;
    }

    /** Does what pending.txt says and writes result.txt. All or nothing; a run that was cut short is resumed. */
    public static boolean run(Path folder, long patienceMillis) throws IOException {
        Path pending = folder.resolve(PENDING);
        if (!Files.exists(pending)) return false;
        String outcome = OK;
        List<Path[]> done = new ArrayList<>();
        try {
            for (Path[] move : read(pending)) {
                move(move[0], move[1], patienceMillis);
                done.add(move);
            }
        } catch (Exception e) {
            outcome = "failed " + e;
            Collections.reverse(done);
            for (Path[] move : done) {
                try {
                    move(move[1], move[0], patienceMillis);
                } catch (Exception undo) {
                    outcome += "; could not put back " + move[0] + ": " + undo;
                }
            }
        }
        Files.write(folder.resolve(RESULT), outcome.getBytes(StandardCharsets.UTF_8));
        Files.deleteIfExists(pending);
        return outcome.equals(OK);
    }

    public static List<Path[]> read(Path pending) throws IOException {
        List<String> lines = Files.readAllLines(pending, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.get(0).equals(HEADER)) throw new IOException("Unknown format of " + pending);
        List<Path[]> moves = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isEmpty()) continue;
            String[] parts = line.split("\t");
            moves.add(new Path[] {path(parts[0]), path(parts[1])});
        }
        return moves;
    }

    private static Path path(String encoded) {
        return Paths.get(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8));
    }

    private static void move(Path from, Path to, long patienceMillis) throws Exception {
        if (!Files.exists(from) && Files.exists(to)) return; // done by a run that was cut short
        if (Files.exists(to)) throw new IOException("Already there: " + to);
        Files.createDirectories(to.getParent());
        long end = System.nanoTime() + patienceMillis * 1_000_000L;
        while (true) {
            try {
                try {
                    Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    moveAcrossDrives(from, to);
                }
                return;
            } catch (IOException e) {
                // An antivirus may still be reading the file.
                if (System.nanoTime() >= end) throw e;
                Thread.sleep(250);
            }
        }
    }

    private static void moveAcrossDrives(Path from, Path to) throws IOException {
        Path part = to.resolveSibling(to.getFileName() + ".part");
        Files.copy(from, part, StandardCopyOption.REPLACE_EXISTING);
        try {
            Files.delete(from);
        } catch (IOException e) {
            Files.deleteIfExists(part);
            throw e;
        }
        Files.move(part, to);
    }
}
