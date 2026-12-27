// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge;

import dev.hopline.api.transport.HoplineTransports;
import dev.hopline.client.HoplineClient;
import dev.hopline.client.settings.HoplineSettings;
import dev.hopline.client.RouteHints;
import dev.hopline.compat.CopyClicks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.IClientCommand;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** /hopline: runs on this computer, never on the server. */
final class HoplineCommand extends CommandBase implements IClientCommand {
    @Override
    public String getName() {
        return "hopline";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/hopline invite | settings | hint off <type>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean allowUsageWithoutPrefix(ICommandSender sender, String message) {
        return false;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws WrongUsageException {
        Minecraft mc = Minecraft.getMinecraft();
        if (args.length == 1 && args[0].equals("invite")) {
            HoplineClient.openNextTick(() -> HoplineClient.invite(mc));
        } else if (args.length == 1 && args[0].equals("settings")) {
            HoplineClient.openNextTick(() -> HoplineSettings.open(null));
        } else if (args.length == 3 && args[0].equals("hint") && args[1].equals("off")) {
            RouteHints.turnOff(mc, args[2]);
        } else if (args.length == 2 && args[0].equals("copy")) {
            // Hopline's own "click to copy" texts (see CopyClicks)
            String text = CopyClicks.text(args[1]);
            if (text != null) GuiScreen.setClipboardString(text);
        } else {
            throw new WrongUsageException(getUsage(sender));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos target) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "invite", "settings", "hint");
        if (args.length == 2 && args[0].equals("hint")) return getListOfStringsMatchingLastWord(args, "off");
        if (args.length == 3 && args[0].equals("hint")) {
            return getListOfStringsMatchingLastWord(args, HoplineTransports.all().stream().map(t -> t.getType()).collect(Collectors.toList()));
        }
        return Collections.emptyList();
    }
}
