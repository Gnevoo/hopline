// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.skins

import dev.hopline.compat.isGameMaster
import dev.hopline.compat.isOwner
import dev.hopline.compat.playerOrNull
import dev.hopline.compat.reply
import dev.hopline.players.PlayerHooks
import dev.hopline.players.SkinAccess
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import java.util.concurrent.CompletableFuture

object SkinCommand {

    fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
        dispatcher.register(
            Commands.literal("skin")
                // `/skin` alone: show how to use it instead of "unknown or incomplete command".
                .executes { ctx ->
                    ctx.source.reply(Component.translatable("hopline.skin.usage"))
                    1
                }
                .then(
                    Commands.literal("url").then(
                        Commands.argument("url", StringArgumentType.string())
                            .executes { ctx -> url(ctx, "classic") }
                            .then(Commands.literal("slim").executes { ctx -> url(ctx, "slim") })
                            .then(Commands.literal("classic").executes { ctx -> url(ctx, "classic") })
                    )
                )
                .then(Commands.literal("reset").executes { ctx -> reset(ctx) })
                .then(
                    Commands.literal("set").then(
                        Commands.argument("player", StringArgumentType.word())
                            // Online players (the skin index is keyed by player, so these are the useful ones).
                            .suggests(dev.hopline.compat.onlinePlayerSuggestions())
                            .then(
                            Commands.argument("name", StringArgumentType.word())
                                .executes { ctx -> setOther(ctx) }
                        )
                    )
                )
                .then(
                    Commands.argument("name", StringArgumentType.word())
                        .executes { ctx -> setName(ctx) }
                )
        )
    }

    private fun check(source: CommandSourceStack, requiresAdmin: Boolean): Component? {
        if (!SkinService.settings.skinsEnabled) {
            return Component.translatable("hopline.skin.error.disabled")
        }
        return when (access(source)) {
            SkinAccess.ALL -> null
            SkinAccess.OWN -> if (requiresAdmin) Component.translatable("hopline.skin.error.admin_only") else null
            SkinAccess.NONE -> Component.translatable(
                if (requiresAdmin) "hopline.skin.error.admin_only" else "hopline.skin.error.not_allowed",
            )
        }
    }

    private fun access(source: CommandSourceStack): SkinAccess {
        val player = source.playerOrNull
        player?.let { PlayerHooks.skinAccess(it) }?.let { return it }
        // The current host runs the world, so it is an admin here even with commands off
        // (a shared world usually has them off, and then nobody would be a game master).
        val admin = source.isGameMaster() || player?.let { isOwner(source.server, it) } == true
        return when {
            admin -> SkinAccess.ALL
            SkinService.settings.customSkinCommands -> SkinAccess.OWN
            else -> SkinAccess.NONE
        }
    }

    private fun setName(ctx: CommandContext<CommandSourceStack>): Int {
        val source = ctx.source
        check(source, false)?.let { source.sendFailure(it); return 0 }
        val player = source.playerOrNull
        if (player == null) {
            source.sendFailure(Component.translatable("hopline.skin.error.player_only"))
            return 0
        }
        reply(source, SkinService.setFromName(source.server, player, StringArgumentType.getString(ctx, "name")))
        return 1
    }

    private fun url(ctx: CommandContext<CommandSourceStack>, model: String): Int {
        val source = ctx.source
        check(source, false)?.let { source.sendFailure(it); return 0 }
        val player = source.playerOrNull
        if (player == null) {
            source.sendFailure(Component.translatable("hopline.skin.error.player_only"))
            return 0
        }
        reply(
            source,
            SkinService.setFromUrl(source.server, player, StringArgumentType.getString(ctx, "url"), model),
        )
        return 1
    }

    private fun reset(ctx: CommandContext<CommandSourceStack>): Int {
        val source = ctx.source
        check(source, false)?.let { source.sendFailure(it); return 0 }
        val player = source.playerOrNull
        if (player == null) {
            source.sendFailure(Component.translatable("hopline.skin.error.player_only"))
            return 0
        }
        reply(source, SkinService.reset(source.server, player))
        return 1
    }

    private fun setOther(ctx: CommandContext<CommandSourceStack>): Int {
        val source = ctx.source
        val server = source.server
        val targetName = StringArgumentType.getString(ctx, "player")
        val target = server.playerList.getPlayerByName(targetName)
        // Changing your own skin follows the same rule as /skin <name>; other players need an admin.
        check(source, requiresAdmin = target == null || target != source.playerOrNull)?.let { source.sendFailure(it); return 0 }
        if (target == null) {
            source.sendFailure(Component.translatable("hopline.skin.error.player_not_found"))
            return 0
        }
        reply(
            source,
            SkinService.setFromName(server, target, StringArgumentType.getString(ctx, "name")),
        )
        return 1
    }

    private fun reply(source: CommandSourceStack, future: CompletableFuture<Pair<Boolean, Component>>) {
        val server = source.server
        future.whenComplete { result, _ ->
            val ok = result?.first ?: false
            val message = result?.second ?: Component.translatable("hopline.skin.error.network")
            server.execute {
                if (ok) {
                    source.reply(message)
                } else {
                    source.sendFailure(message)
                }
            }
        }
    }
}
