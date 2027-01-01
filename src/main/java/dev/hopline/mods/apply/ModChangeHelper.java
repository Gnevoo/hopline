// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods.apply;

import java.io.IOException;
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
 * Moves mod files while the game closes. {@code pending.txt} has one "from[tab]to" per line, both Base64 of the UTF-8 path,
 * after a header; {@code result.txt} says afterwards how it went.
 */
public final class ModChangeHelper {
    public static final String PENDING = "pending.txt";
    public static final String RESULT = "result.txt";
    public static final String HEADER = "hopline-mods 1";
    public static final String OK = "ok";

    private ModChangeHelper() {}

    /** Does what pending.txt says and writes result.txt. All or nothing; a run that was cut short is resumed. */
    public static boolean run(Path folder) throws IOException {
        Path pending = folder.resolve(PENDING);
        if (!Files.exists(pending)) return false;
        String outcome = OK;
        List<Path[]> done = new ArrayList<>();
        try {
            for (Path[] move : read(pending)) {
                move(move[0], move[1]);
                done.add(move);
            }
        } catch (Exception e) {
            outcome = "failed " + e;
            Collections.reverse(done);
            for (Path[] move : done) {
                try {
                    move(move[1], move[0]);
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

    private static void move(Path from, Path to) throws IOException {
        if (!Files.exists(from) && Files.exists(to)) return; // done by a run that was cut short
        if (Files.exists(to)) throw new IOException("Already there: " + to);
        Files.createDirectories(to.getParent());
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            moveAcrossDrives(from, to);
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
