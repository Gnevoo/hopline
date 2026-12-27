// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.host

import dev.hopline.invite.HopInviteCodec
import dev.hopline.transport.HostTransports
import dev.hopline.transport.Transport
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class InviteReadyTest {
    private fun session() =
        HoplineHost.Session(Any(), "World", "5f2f7b0e-7d0b-4c1e-9d57-3c1c1f0a7c11", 25565, HostTransports(25565) { })
            .apply { p2pTransport = Transport("lan", "192.168.1.2:25565") }

    @Test
    fun `there is no invite to copy until the P2P part has finished`() {
        val session = session()
        assertNull(session.inviteCode())
        session.p2pFinished = true
        assertEquals(session.roomId, assertNotNull(HopInviteCodec.decode(session.inviteCode())).room)
    }

    @Test
    fun `a P2P part that never finishes does not hold the invite back for ever`() {
        val session = session()
        session.inviteDeadlineNanos = System.nanoTime()
        assertNotNull(session.inviteCode())
    }
}
