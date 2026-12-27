// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.util

import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path

/** The whole file as UTF-8 (Files.readString needs Java 11); fails on malformed text like that one. */
internal fun readUtf8(file: Path): String =
    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Files.readAllBytes(file))).toString()

/** Replaces the file's content with [text] as UTF-8 (Files.writeString needs Java 11). */
internal fun writeUtf8(file: Path, text: String) {
    Files.write(file, text.toByteArray(Charsets.UTF_8))
}
