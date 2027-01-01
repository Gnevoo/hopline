// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import com.sun.net.httpserver.HttpServer
import dev.hopline.api.sync.HostLink
import dev.hopline.api.sync.ModFileSource
import dev.hopline.util.parseJson
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.function.BooleanSupplier
import java.util.function.LongConsumer
import java.util.zip.ZipFile
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModDownloadsTest {
    @TempDir
    lateinit var root: Path

    private val files = HashMap<String, ByteArray>()
    private var status = 200
    private var lookups = 0
    private val server: HttpServer = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0).apply {
        createContext("/v2/version_files") { exchange ->
            lookups++
            val asked = parseJson(String(exchange.requestBody.readBytes())).asJsonObject
            assertEquals("sha512", asked.get("algorithm").asString)
            val found = asked.getAsJsonArray("hashes").map { it.asString }.filter { it in files }
            val answer = found.joinToString(",", "{", "}") {
                """"$it":{"files":[{"hashes":{"sha512":"other"},"url":"https://elsewhere/x"},{"hashes":{"sha512":"$it"},"url":"${base()}/files/$it"}]}"""
            }.toByteArray()
            exchange.sendResponseHeaders(status, answer.size.toLong())
            exchange.responseBody.use { it.write(answer) }
        }
        createContext("/files/") { exchange ->
            val bytes = files.getValue(exchange.requestURI.path.substringAfterLast('/'))
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }

    private fun base() = "http://127.0.0.1:${server.address.port}"
    private val mods get() = root.resolve("mods")
    private val changes by lazy { ModChanges(root.resolve("hopline"), { mods }) }
    private fun modrinth() = ModrinthFiles(apiBase = base(), fileBase = "${base()}/files/")

    @AfterEach
    fun stop() = server.stop(0)

    private fun publish(mod: SharedMod, content: String = "${mod.id} ${mod.version}") = mod.also { files[it.sha512] = content.toByteArray() }

    @Test
    fun `each mod says where it comes from`() {
        val a = publish(shared("a", "1"))
        val b = shared("b", "1")
        val downloads = ModDownloads(modrinth(), changes)
        val plan = downloads.plan(listOf(a, b).map { ModChange(it, emptyList()) })
        assertEquals(listOf(ModOrigin.MODRINTH, ModOrigin.NONE), plan.map { it.origin })
        assertFailsWith<IOException> { downloads.fetch(plan, "World", { false }) {} }
        assertNull(changes.pending())
    }

    /** A host that gives [files], each written as [content] says. */
    private fun host(vararg files: SharedMod, content: (SharedMod) -> String = { "${it.id} ${it.version}" }) = object : ModFileSource {
        override fun available(link: HostLink, mods: List<SharedMod>): Set<String> =
            files.map { it.sha512 }.toSet().intersect(mods.map { it.sha512 }.toSet())

        override fun fetch(link: HostLink, mod: SharedMod, isCancelled: BooleanSupplier, onBytes: LongConsumer): Path =
            root.resolve("given.tmp").also { Files.write(it, content(mod).toByteArray()) }.also { onBytes.accept(mod.size) }
    }

    private val link = HostLink(InetSocketAddress("127.0.0.1", 1), ByteArray(32))

    @Test
    fun `the host gives only what Modrinth does not have`() {
        val a = publish(shared("a", "1"))
        val b = shared("b", "1")
        val c = shared("c", "1")
        val downloads = ModDownloads(modrinth(), changes, link, listOf(host(a, b)))
        val plan = downloads.plan(listOf(a, b, c).map { ModChange(it, emptyList()) })
        assertEquals(listOf(ModOrigin.MODRINTH, ModOrigin.HOST, ModOrigin.NONE), plan.map { it.origin })
        downloads.fetch(plan.take(2), "World", { false }) {}
        assertEquals(setOf("a", "b"), changes.pending()!!.added.map { it.name }.toSet())
    }

    @Test
    fun `a file of the host that is not the announced one is not installed`() {
        val b = shared("b", "1")
        val downloads = ModDownloads(modrinth(), changes, link, listOf(host(b) { "b 2" }))
        assertFailsWith<IOException> { downloads.fetch(downloads.plan(listOf(ModChange(b, emptyList()))), "World", { false }) {} }
        assertNull(changes.pending())
    }

    @Test
    fun `when Modrinth does not answer there is no plan`() {
        status = 503
        assertFailsWith<IOException> { ModDownloads(modrinth(), changes).plan(listOf(ModChange(shared("a", "1"), emptyList()))) }
    }

    @Test
    fun `an address outside Modrinth's own is not used`() {
        val a = publish(shared("a", "1"))
        assertEquals(emptyMap(), ModrinthFiles(apiBase = base(), fileBase = "https://cdn.modrinth.com/").find(listOf(a.sha512)))
    }

    @Test
    fun `a file that is not the announced one is thrown away and nothing waits`() {
        val good = publish(shared("good", "1"))
        for (content in listOf("bad 2", "bad 1 and much more", "ba")) {
            val bad = publish(shared("bad", "1"), content)
            val downloads = ModDownloads(modrinth(), changes)
            val plan = downloads.plan(listOf(ModChange(good, emptyList()), ModChange(bad, emptyList())))
            assertFailsWith<IOException> { downloads.fetch(plan, "World", { false }) {} }
            assertNull(changes.pending())
            assertTrue(Files.notExists(changes.stagedFile(bad.sha512)))
        }
    }

    @Test
    fun `cancelling leaves nothing waiting`() {
        val a = publish(shared("a", "1"))
        val downloads = ModDownloads(modrinth(), changes)
        assertFailsWith<CancelledDownload> { downloads.fetch(downloads.plan(listOf(ModChange(a, emptyList()))), "World", { true }) {} }
        assertNull(changes.pending())
    }

    @Test
    fun `progress ends at the total size`() {
        val list = listOf(publish(shared("a", "1")), publish(shared("bb", "1")))
        val downloads = ModDownloads(modrinth(), changes)
        val seen = ArrayList<Long>()
        downloads.fetch(downloads.plan(list.map { ModChange(it, emptyList()) }), "World", { false }) { seen.add(it) }
        assertEquals(list.sumOf { it.size }, seen.last())
        assertEquals(seen.sorted(), seen)
        assertEquals(2, changes.pending()!!.added.size)
    }

    @Test
    fun `a modpack links what Modrinth has and carries the rest`() {
        val a = publish(shared("a", "1"))
        val b = shared("b", "1")
        val jars = listOf(a, b).associateWith { installed(mods, it.id, it.version).file }
        val pack = root.resolve("out/pack.mrpack")
        val result = ModpackExport.write(pack, "Mine", listOfMods(a, b), jars::getValue, modrinth())
        assertEquals(1 to 1, result.linked to result.inside)
        ZipFile(pack.toFile()).use { zip ->
            val index = parseJson(String(zip.getInputStream(zip.getEntry("modrinth.index.json")).readBytes())).asJsonObject
            assertEquals("0.16.0", index.getAsJsonObject("dependencies").get("fabric-loader").asString)
            val file = index.getAsJsonArray("files").single().asJsonObject
            assertEquals("mods/a-1.jar", file.get("path").asString)
            assertEquals(a.sha512, file.getAsJsonObject("hashes").get("sha512").asString)
            assertEquals("b 1", String(zip.getInputStream(zip.getEntry("overrides/mods/b-1.jar")).readBytes()))
        }
    }

    @Test
    fun `many files are asked for in few questions`() {
        modrinth().find((1..450).map { hash("SHA-512", "$it".toByteArray()) })
        assertEquals(3, lookups)
    }
}
