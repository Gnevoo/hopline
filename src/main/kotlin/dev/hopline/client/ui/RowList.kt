// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.client.ui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ContainerObjectSelectionList

/**
 * Centered selection list for list screens built on Hopline: the scrollbar sits 6 px right of
 * the row column ([getRowWidth], set by each subclass), and [replaceEntries] swaps all rows.
 */
abstract class RowList<E : ContainerObjectSelectionList.Entry<E>>(
    mc: Minecraft,
    width: Int,
    height: Int,
    y: Int,
    itemHeight: Int,
)
// Below 1.20.2 the height is the screen's: what hides the rows under the list is drawn down to it.
//? if >=1.20.2 {
    : ContainerObjectSelectionList<E>(mc, width, height, y, itemHeight)
//?} else
/*    : ContainerObjectSelectionList<E>(mc, width, mc.window.guiScaledHeight, y, y + height, itemHeight)*/
{

    /** Width of the row column in the middle of the list; also fixes the scrollbar position. */
    abstract override fun getRowWidth(): Int

    //? if >=1.21.4 {
    /*override fun scrollBarX(): Int = this.width / 2 + getRowWidth() / 2 + 6
    *///?} else
    override fun getScrollbarPosition(): Int = this.width / 2 + getRowWidth() / 2 + 6

    //? if <1.14 {
    /*private var selected: E? = null

    fun getSelected(): E? = selected

    open fun setSelected(entry: E?) {
        selected = entry
    }

    override fun isSelectedItem(index: Int): Boolean = selected != null && children().getOrNull(index) === selected
    *///?}

    /** Removes every current entry and adds [entries] in order. */
    fun replaceEntries(entries: List<E>) {
        clearEntries()
        for (entry in entries) {
            addEntry(entry)
        }
    }
}
