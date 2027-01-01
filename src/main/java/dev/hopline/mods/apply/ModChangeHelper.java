// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods.apply;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/**
 * Changes the mod files while the game closes. After a header, {@code pending.txt} has one change per line, its paths in
 * Base64 of UTF-8 and split by tabs: "from, to" moves a file, and "from, to, copy" writes the contents of from over to, of
 * which there is a copy. {@code result.txt} says afterwards how it went.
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
                if (move.length == 3) {
                    done.add(move); // before it starts: a write that fails halfway has to be undone too
                    writeOver(move[0], move[1]);
                } else {
                    move(move[0], move[1]);
                    done.add(move);
                }
            }
        } catch (Exception e) {
            outcome = "failed " + e;
            Collections.reverse(done);
            for (Path[] move : done) {
                try {
                    if (move.length == 3) writeOver(move[2], move[1]);
                    else move(move[1], move[0]);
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
            Path[] paths = new Path[parts.length];
            for (int i = 0; i < parts.length; i++) paths[i] = path(parts[i]);
            moves.add(paths);
        }
        return moves;
    }

    private static Path path(String encoded) {
        return Paths.get(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8));
    }

    /**
     * Windows does not let anyone move or delete a jar that Java has open, but it does let its contents be written. All of
     * the new contents are in memory before the first byte is written.
     */
    private static void writeOver(Path from, Path to) throws IOException {
        ByteBuffer contents = ByteBuffer.wrap(Files.readAllBytes(from));
        try (FileChannel file = FileChannel.open(to, StandardOpenOption.WRITE)) {
            while (contents.hasRemaining()) file.write(contents);
            file.truncate(contents.limit());
            file.force(true);
        }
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
