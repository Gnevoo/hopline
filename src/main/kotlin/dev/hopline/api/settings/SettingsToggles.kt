// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.api.settings

import dev.hopline.HookRegistration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.BooleanSupplier
import java.util.function.Consumer

/** A yes or no another mod adds to Hopline's settings. [titleKey] and [descriptionKey] are translation keys; lower [order] first. */
class SettingsToggle(
    val id: String,
    val order: Int,
    val titleKey: String,
    val descriptionKey: String,
    val get: BooleanSupplier,
    val set: Consumer<Boolean>,
)

object SettingsToggles {
    private val toggles = CopyOnWriteArrayList<SettingsToggle>()

    /** Registers [toggle]; the same id again replaces the old one. */
    @JvmStatic
    @Synchronized
    fun register(toggle: SettingsToggle): HookRegistration {
        toggles.removeIf { it.id == toggle.id }
        toggles.add(toggle)
        return HookRegistration { toggles.remove(toggle) }
    }

    internal fun sorted(): List<SettingsToggle> = toggles.toList().sortedWith(compareBy({ it.order }, { it.id }))
}
