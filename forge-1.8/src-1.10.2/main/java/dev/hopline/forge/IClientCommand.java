// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import net.minecraft.command.ICommandSender;

/** Forge's own one came later. ClientCommandsMixin asks it. */
public interface IClientCommand {
    boolean allowUsageWithoutPrefix(ICommandSender sender, String message);
}
