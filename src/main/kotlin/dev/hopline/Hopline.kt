// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline

//? if >=1.17 {
import org.slf4j.Logger
import org.slf4j.LoggerFactory
//?} else {
/*import org.apache.logging.log4j.Logger
import org.apache.logging.log4j.LogManager
*///?}
import java.util.function.Supplier

/** Hopline: play a singleplayer world with friends, no accounts and no cloud. */
object Hopline {
    const val MOD_ID = "hopline"

    @JvmField
    val LOG: Logger =
        //? if >=1.17 {
        LoggerFactory.getLogger("Hopline")
        //?} else
        /*LogManager.getLogger("Hopline")*/

    /** "modid@version" of every loaded mod; set by the loader entrypoint. */
    @JvmStatic
    var modListProvider: () -> List<String> = { emptyList() }

    @JvmStatic
    fun setModList(supplier: Supplier<List<String>>) {
        modListProvider = { supplier.get() }
    }

    @JvmStatic
    fun init(platform: String) {
        LOG.info("Hopline init on {}", platform)
    }
}
