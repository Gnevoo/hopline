// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ModListQueryTest {
    private val guest = ByteArray(32) { 1 }
    private val big = listOfMods(*(1..600).map { shared("mod$it", "1.$it", "content $it") }.toTypedArray())

    private fun ask(host: ModListQuery.Host, millis: Long = 10_000, lose: () -> Boolean = { false }): SharedModList? {
        val answers = ArrayDeque<ByteArray>()
        return ModListQuery.collect(
            "nonce", System.nanoTime() + millis * 1_000_000,
            ask = { question -> host.answer(guest, question)?.takeIf { !lose() }?.let(answers::add) },
            next = { wait -> answers.removeFirstOrNull() ?: null.also { Thread.sleep(minOf(wait, 20)) } },
        )
    }

    @Test
    fun `a long list arrives in pieces`() = assertEquals(big, ask(ModListQuery.Host(big)))

    @Test
    fun `lost pieces are asked for again`() {
        val random = Random(4)
        assertEquals(big, ask(ModListQuery.Host(big), 30_000) { random.nextInt(4) == 0 })
    }

    @Test
    fun `a host that does not know the question is given up on`() =
        assertNull(ModListQuery.collect("n", System.nanoTime() + 100_000_000, ask = {}, next = { Thread.sleep(it); null }))

    @Test
    fun `nonsense gets no answer`() {
        val host = ModListQuery.Host(big)
        for (bad in listOf("", "[]", "{}", """{"n":"a","i":-1}""", """{"n":"a","i":9999}""", """{"n":"${"a".repeat(65)}","i":0}""")) {
            assertNull(host.answer(guest, bad.toByteArray()), bad)
        }
    }

    @Test
    fun `answers to somebody else's question are ignored`() {
        val host = ModListQuery.Host(big)
        assertNull(ModListQuery.collect("mine", System.nanoTime() + 200_000_000, ask = {}, next = { host.answer(guest, ModListQuery.question("theirs", 0)) }))
    }
}
