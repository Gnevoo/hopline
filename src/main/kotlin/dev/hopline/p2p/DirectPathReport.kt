// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.p2p

/**
 * Why a session has no direct path, for the log: which player the packets do not reach. What stops them (a firewall,
 * an antivirus, the router) cannot be seen from here, so the text only names the likely causes.
 */
internal object DirectPathReport {
    /**
     * @param peer the other player, as the log should call them
     * @param tried whether the peer gave any direct address
     * @param probesIn direct probes of [peer] that reached this PC
     * @param answersIn direct answers of [peer] to our probes: each one proves both directions
     */
    fun describe(peer: String, tried: Boolean, probesIn: Int, answersIn: Int): String = "no direct connection with $peer: " + when {
        answersIn > 0 -> "it worked and then stopped"
        probesIn > 0 ->
            "their packets reach this PC, but ours do not reach them. Likely cause: the firewall, antivirus or router of " +
                "$peer blocks them; less likely, this PC blocks what it sends"
        !tried -> "$peer gave no direct address to try"
        else ->
            "none of their packets reach this PC. Either this PC's firewall, antivirus or router blocks them, or the two " +
                "networks do not allow direct connections. The log of $peer tells whether ours arrive there"
    }
}
