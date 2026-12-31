// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mods

import dev.hopline.invite.HopInvite
import dev.hopline.invite.HopInviteCodec
import dev.hopline.transport.Transport
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun `a host that does not share its mods says only that, at once`() {
        val host = ModListQuery.Host(null)
        val answer = String(host.answer(guest, ModListQuery.question("n", 0))!!)
        assertEquals("""{"n":"n","i":0,"of":0,"d":""}""", answer)
        val before = System.nanoTime()
        assertNull(ask(host, 10_000))
        assertTrue(System.nanoTime() - before < 5_000_000_000)
    }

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

    private fun invite(tellsMods: Boolean) =
        HopInvite("World", "5f2f7b0e-7d0b-4c1e-9d57-3c1c1f0a7c11", listOf(Transport("lan", "192.168.1.2:25565")), tellsMods)

    private fun answerAfter(millis: Long) = CompletableFuture.supplyAsync { Thread.sleep(millis); big }

    @Test
    fun `an answer that comes later than the connection is waited for`() {
        // Seen in the game: the way to the host was there at once and the answer took over a second more.
        assertEquals(big, ModListQuery.await(answerAfter(1_500), invite(tellsMods = false)))
        assertEquals(big, ModListQuery.await(answerAfter(3_500), invite(tellsMods = true)))
    }

    @Test
    fun `a host that never answers does not stop the guest`() =
        assertNull(ModListQuery.await(CompletableFuture(), invite(tellsMods = true), waitMillis = 50))

    @Test
    fun `an invite says whether its host answers`() {
        for (tells in listOf(true, false)) assertEquals(invite(tells), HopInviteCodec.decode(HopInviteCodec.encode(invite(tells))))
    }
}
