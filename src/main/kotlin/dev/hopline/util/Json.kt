// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.util

import com.google.gson.Gson
import com.google.gson.GsonBuilder

/** Shared Gson instances (Gson is thread-safe). Files that need another configuration build their own. */
object Json {
    /** Gson defaults. */
    val default: Gson = Gson()

    /** HTML escaping off, nulls omitted. */
    val compact: Gson = GsonBuilder().disableHtmlEscaping().create()

    /** HTML escaping off, nulls written. */
    val withNulls: Gson = GsonBuilder().disableHtmlEscaping().serializeNulls().create()
}

/** Parses [text] (The Gson of Minecraft 1.16 and 1.17 has no static parse method yet). */
internal fun parseJson(text: String): com.google.gson.JsonElement =
    //? if >=1.18 {
    com.google.gson.JsonParser.parseString(text)
    //?} else
    /*com.google.gson.JsonParser().parse(text)*/
