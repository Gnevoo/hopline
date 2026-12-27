// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import com.google.gson.JsonObject
import dev.hopline.util.arr
import dev.hopline.util.obj
import dev.hopline.util.parseJson
import dev.hopline.util.str
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Finds files on Modrinth by their SHA-512: what is there is exactly the file somebody else has. */
internal class ModrinthFiles(
    private val http: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
    private val apiBase: String = System.getProperty(API_BASE_PROPERTY) ?: "https://api.modrinth.com",
    private val fileBase: String = System.getProperty(FILE_BASE_PROPERTY) ?: "https://cdn.modrinth.com/",
) {
    /** The download address of each of [hashes] Modrinth has. Throws when Modrinth cannot be asked: that is not "it has none". */
    fun find(hashes: Collection<String>): Map<String, String> {
        val found = HashMap<String, String>()
        for (some in hashes.distinct().chunked(HASHES_PER_REQUEST)) {
            val body = JsonObject().apply {
                add("hashes", com.google.gson.JsonArray().apply { some.forEach { add(com.google.gson.JsonPrimitive(it)) } })
                addProperty("algorithm", "sha512")
            }
            val request = HttpRequest.newBuilder(URI.create("${apiBase.trimEnd('/')}/v2/version_files"))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build()
            val response = http.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) throw IOException("Modrinth answered ${response.statusCode()}")
            val versions = try {
                parseJson(response.body()).asJsonObject
            } catch (e: Exception) {
                throw IOException("Modrinth's answer could not be read", e)
            }
            for (hash in some) {
                versions.obj(hash)?.let { addressOf(it, hash) }?.let { found[hash] = it }
            }
        }
        return found
    }

    private fun addressOf(version: JsonObject, hash: String): String? =
        version.arr("files")?.filter { it.isJsonObject }?.map { it.asJsonObject }
            ?.firstOrNull { it.obj("hashes")?.str("sha512") == hash }
            ?.str("url")?.takeIf { it.startsWith(fileBase) }

    fun open(url: String): java.io.InputStream {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).header("User-Agent", USER_AGENT).GET().build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() != 200) {
            response.body().close()
            throw IOException("Modrinth answered ${response.statusCode()}")
        }
        return response.body()
    }

    companion object {
        const val API_BASE_PROPERTY = "hopline.modrinth.api"
        const val FILE_BASE_PROPERTY = "hopline.modrinth.files"
        private const val HASHES_PER_REQUEST = 200

        // Modrinth asks clients to say which program they are.
        private val USER_AGENT: String
            get() = "Gnevoo/hopline/" + (dev.hopline.Hopline.modListProvider().firstOrNull { it.startsWith("hopline@") }?.substringAfter('@') ?: "dev")
    }
}
