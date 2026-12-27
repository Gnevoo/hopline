// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabHeadsTest {
    @Test
    fun `heads show after an invite until the world is left`() {
        TabHeads.tick(inWorld = false, lastJoinWasInvite = true)
        assertFalse(TabHeads.shown(false))
        TabHeads.tick(inWorld = true, lastJoinWasInvite = true)
        TabHeads.tick(inWorld = true, lastJoinWasInvite = false)
        assertTrue(TabHeads.shown(false))
        TabHeads.tick(inWorld = false, lastJoinWasInvite = false)
        assertFalse(TabHeads.shown(false))
    }

    @Test
    fun `other worlds stay as Minecraft decides, unless a mod says they sync skins`() {
        assertTrue(TabHeads.shown(true))
        var permanent = false
        val hook = TabHeads.register { permanent }
        val broken = TabHeads.register { error("broken mod") }
        assertFalse(TabHeads.shown(false))
        permanent = true
        assertTrue(TabHeads.shown(false))
        broken.close()
        hook.close()
        assertFalse(TabHeads.shown(false))
    }
}
