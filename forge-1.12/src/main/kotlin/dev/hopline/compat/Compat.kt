// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
@file:JvmName("Compat")

package dev.hopline.compat

import com.mojang.authlib.GameProfile
import dev.hopline.compat.legacy.GuiGraphics
import dev.hopline.compat.legacy.Texts
import dev.hopline.mc.CommandSourceStack
import dev.hopline.mc.Component
import dev.hopline.mc.CompoundTag
import dev.hopline.mc.EditBox
import dev.hopline.mc.Font
import dev.hopline.mc.FormattedCharSequence
import dev.hopline.mc.FriendlyByteBuf
import dev.hopline.mc.MultiLineLabel
import dev.hopline.mc.NativeImage
import dev.hopline.mc.Screen
import dev.hopline.mc.ServerPlayer
import dev.hopline.mc.SystemToast
import dev.hopline.mc.TextColor
import dev.hopline.mc.ToastSink
import dev.hopline.mc.contains
import dev.hopline.mc.copy
import dev.hopline.mc.string
import dev.hopline.mc.toasts
import dev.hopline.mc.withColor
import dev.hopline.mc.withStyle
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiMainMenu
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.multiplayer.ServerAddress
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.nbt.CompressedStreamTools
import net.minecraft.server.MinecraftServer
import net.minecraft.server.integrated.IntegratedServer
import net.minecraft.server.management.PlayerList
import net.minecraft.server.management.PlayerProfileCache
import net.minecraft.server.management.UserListWhitelistEntry
import net.minecraft.util.ResourceLocation
import net.minecraft.util.text.TextComponentTranslation
import net.minecraft.util.text.event.ClickEvent
import net.minecraft.util.text.event.HoverEvent
import net.minecraft.world.GameType
import net.minecraftforge.fml.client.FMLClientHandler
import net.minecraftforge.fml.common.registry.ForgeRegistries
import org.lwjgl.input.Mouse
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

// The 1.12.2 version of src/main/kotlin/dev/hopline/compat/Compat.kt: same functions, so the shared sources
// need not know which one they get.

fun mcVersionName(): String = "1.12.2"
fun mcProtocolVersion(): Int = 340

fun registeredNamespaces(): Set<String> =
    listOf(ForgeRegistries.BLOCKS, ForgeRegistries.ITEMS, ForgeRegistries.ENTITIES)
        .flatMapTo(HashSet()) { registry -> registry.keys.map { it.namespace } }

// --- drawing

fun GuiGraphics.pushPose() = GlStateManager.pushMatrix()
fun GuiGraphics.popPose() = GlStateManager.popMatrix()
fun GuiGraphics.translate(x: Float, y: Float) = GlStateManager.translate(x, y, 0f)

fun GuiGraphics.blitTexture(
    id: ResourceLocation, x: Int, y: Int, u: Float, v: Float,
    w: Int, h: Int, regionW: Int, regionH: Int, texW: Int, texH: Int,
) {
    Minecraft.getMinecraft().textureManager.bindTexture(id)
    GlStateManager.color(1f, 1f, 1f, 1f)
    GlStateManager.enableBlend()
    Gui.drawScaledCustomSizeModalRect(x, y, u, v, regionW, regionH, w, h, texW.toFloat(), texH.toFloat())
}

fun GuiGraphics.tooltip(font: Font, text: Component, x: Int, y: Int) = renderTooltip(font, text, x, y)

@Suppress("UNUSED_PARAMETER")
fun MultiLineLabel.drawCentered(g: GuiGraphics, x: Int, y: Int, lineHeight: Int) = draw(x, y, lineHeight, true)

@Suppress("UNUSED_PARAMETER")
fun MultiLineLabel.drawLeft(g: GuiGraphics, x: Int, y: Int, lineHeight: Int) = draw(x, y, lineHeight, false)

fun multiLineLabel(font: Font, width: Int, maxLines: Int, text: Component): MultiLineLabel =
    MultiLineLabel.create(font, text, width, maxLines)

fun colored(text: Component, rgb: Int): Component = text.copy().withStyle { it.withColor(TextColor.fromRgb(rgb and 0xFFFFFF)) }

fun guiMouseX(): Int = Minecraft.getMinecraft().let { Mouse.getX() * ScaledResolution(it).scaledWidth / it.displayWidth }
fun guiMouseY(): Int = Minecraft.getMinecraft().let {
    val height = ScaledResolution(it).scaledHeight
    height - Mouse.getY() * height / it.displayHeight - 1
}

// --- widgets

fun EditBox.textFormatter(format: (String, Int) -> FormattedCharSequence) = setFormatter(format)
fun EditBox.emptyHint(text: Component) = setSuggestion(if (value.isEmpty()) text.string else null)
fun EditBox.cursorToEnd() = moveCursorToEnd()
fun GuiButton.setShown(shown: Boolean) {
    visible = shown
}

// --- client

typealias ToastId = SystemToast.SystemToastIds
val TOAST_PERIODIC: ToastId = SystemToast.SystemToastIds.TUTORIAL_HINT
val TOAST_UNSECURE: ToastId = SystemToast.SystemToastIds.TUTORIAL_HINT

val Minecraft.toastSink: ToastSink get() = toasts
fun Minecraft.longToast(id: ToastId, title: Component, body: Component) = SystemToast.add(toasts, id, title, body)
fun closeGame(mc: Minecraft) = mc.shutdown()
fun Minecraft.show(screen: Screen?) = displayGuiScreen(screen)
/** The shared sources import this one; on 1.12.2 the game has a field of the same name. */
@Suppress("EXTENSION_SHADOWED_BY_MEMBER")
val Minecraft.currentScreen: Screen? get() = currentScreen
fun Minecraft.chatMessage(text: Component) = ingameGUI.chatGUI.printChatMessage(text)
fun Minecraft.overlayMessage(text: Component, animate: Boolean) = ingameGUI.setOverlayMessage(text, animate)
val Minecraft.hudHidden: Boolean get() = gameSettings.hideGUI
val Minecraft.accountId: UUID? get() = session.profile.id

fun openLink(url: String) {
    // As vanilla's own link screen does; LWJGL 2 has no other way
    java.awt.Desktop.getDesktop().browse(java.net.URI(url))
}

fun openFolder(dir: java.io.File) = net.minecraft.client.renderer.OpenGlHelper.openFile(dir)

/** A plain screen with one line, while something blocks the game. */
class MessageScreen(private val message: Component) : Screen() {
    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawBackground(0)
        drawCenteredString(fontRenderer, message.formattedText, width / 2, height / 2 - 4, 0xFFFFFF)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) = Unit
}

fun Minecraft.leaveWorld(screen: Screen) {
    world?.sendQuittingDisconnectingPacket()
    loadWorld(null)
    displayGuiScreen(screen)
}

@Suppress("UNUSED_PARAMETER")
fun Minecraft.openLocalWorld(levelId: String, lastScreen: Screen?, onCancel: () -> Unit) {
    val name = saveLoader.getWorldInfo(levelId)?.worldName ?: levelId
    FMLClientHandler.instance().tryLoadExistingWorld(net.minecraft.client.gui.GuiWorldSelection(lastScreen ?: GuiMainMenu()), summaryOf(levelId, name))
}

private fun Minecraft.summaryOf(levelId: String, name: String): net.minecraft.world.storage.WorldSummary =
    saveLoader.saveList.firstOrNull { it.fileName == levelId } ?: throw IllegalStateException("World $name not found")

// --- chat

fun openUrlClick(url: String): ClickEvent = ClickEvent(ClickEvent.Action.OPEN_URL, url)
fun runCommandClick(command: String): ClickEvent = ClickEvent(ClickEvent.Action.RUN_COMMAND, command)
fun openFileClick(path: Path): ClickEvent = ClickEvent(ClickEvent.Action.OPEN_FILE, path.toString())
fun showTextHover(text: Component): HoverEvent = HoverEvent(HoverEvent.Action.SHOW_TEXT, text)

/** 1.12.2 has no "copy to clipboard": the click runs `/hopline copy <n>`, which stays on this computer. */
object CopyClicks {
    const val COMMAND = "/hopline copy "
    private val texts = ConcurrentHashMap<Int, String>()
    private val next = AtomicInteger()

    internal fun add(text: String): String = COMMAND + next.incrementAndGet().also { texts[it] = text }

    @JvmStatic
    fun text(number: String): String? = number.toIntOrNull()?.let(texts::get)
}

fun copyClick(text: String): ClickEvent = ClickEvent(ClickEvent.Action.RUN_COMMAND, CopyClicks.add(text))

fun copiedText(click: ClickEvent?): String? {
    val command = click?.takeIf { it.action == ClickEvent.Action.RUN_COMMAND }?.value ?: return null
    return if (command.startsWith(CopyClicks.COMMAND)) CopyClicks.text(command.removePrefix(CopyClicks.COMMAND)) else null
}

fun translationKey(text: Component?): String? = (text as? TextComponentTranslation)?.key
fun translationArgs(text: Component?): Array<out Any?> = (text as? TextComponentTranslation)?.formatArgs ?: emptyArray()

// --- files and pictures

fun CompoundTag.compoundOrEmpty(key: String): CompoundTag = getCompoundTag(key)
fun CompoundTag.stringOr(key: String, default: String): String = if (contains(key)) getString(key) else default
fun readNbtFile(path: Path): CompoundTag = Files.newInputStream(path).use { CompressedStreamTools.readCompressed(it) }
fun writeNbtFile(tag: CompoundTag, path: Path) = Files.newOutputStream(path).use { CompressedStreamTools.writeCompressed(tag, it) }
fun NativeImage.pixelAbgr(x: Int, y: Int): Int = getPixelRGBA(x, y)
fun NativeImage.setPixelAbgr(x: Int, y: Int, abgr: Int) = setPixelRGBA(x, y, abgr)

// --- players

typealias PlayerKey = GameProfile

fun ServerPlayer.playerKey(): PlayerKey = gameProfile
fun keyOf(profile: GameProfile): PlayerKey = profile
fun offlineKey(name: String): PlayerKey = GameProfile(offlineUuid(name), name)
fun offlineUuid(name: String): UUID = EntityPlayer.getOfflineUUID(name)
fun lookupKey(server: MinecraftServer, name: String): PlayerKey? = server.playerProfileCache.getGameProfileForUsername(name)
fun whitelistEntry(key: PlayerKey): UserListWhitelistEntry = UserListWhitelistEntry(key)

/** 1.12.2 knows the owner of a singleplayer world by name only. */
fun isOwner(server: MinecraftServer, player: ServerPlayer): Boolean =
    server.isSinglePlayer && server.serverOwner.equals(player.gameProfile.name, ignoreCase = true)

fun singleplayerId(server: MinecraftServer): UUID? = if (server is IntegratedServer) Minecraft.getMinecraft().accountId else null
val ServerPlayer.hostServer: MinecraftServer get() = server
val ServerPlayer.peerAddress: java.net.SocketAddress? get() = connection.netManager.remoteAddress
fun ServerPlayer.latencyMs(): Int = ping
val MinecraftServer.playerListOrNull: PlayerList? get() = playerList
val GameProfile.nameOrNull: String? get() = name

fun withId(profile: GameProfile, id: UUID): GameProfile {
    val out = GameProfile(id, profile.name)
    out.properties.putAll(profile.properties)
    return out
}

fun profileWith(id: UUID, name: String, property: com.mojang.authlib.properties.Property): GameProfile {
    val out = GameProfile(id, name)
    out.properties.put(property.name, property)
    return out
}

// --- hosting

/** The name of the folder of the world that [server] runs. */
fun levelIdOf(server: MinecraftServer): String? = server.folderName

/** The port the next world should open on; the mixin on the integrated server reads it. */
object LanPort {
    @JvmField
    @Volatile
    var wanted: Int = 0
}

fun publishLan(server: IntegratedServer, gameType: GameType, cheats: Boolean, port: Int): Boolean {
    LanPort.wanted = port
    try {
        return server.shareToLAN(gameType, cheats) != null
    } finally {
        LanPort.wanted = 0
    }
}

fun setCommandsForEveryone(server: MinecraftServer, allow: Boolean) = server.playerList.setCommandsAllowedForAll(allow)
internal fun setOnlineLookups(@Suppress("UNUSED_PARAMETER") server: MinecraftServer, online: Boolean) = PlayerProfileCache.setOnlineMode(online)
fun setPvp(server: IntegratedServer, allowed: Boolean) {
    server.setAllowPvp(allowed)
}

fun setWhitelistEnabled(server: MinecraftServer, enabled: Boolean) {
    server.playerList.isWhiteListEnabled = enabled
}

// --- commands

fun CommandSourceStack.isGameMaster(): Boolean = sender.canUseCommand(2, "gamemode")
val CommandSourceStack.playerOrNull: ServerPlayer? get() = sender.commandSenderEntity as? ServerPlayer
fun CommandSourceStack.reply(message: Component) = sendSuccess(message)

fun suggestMatching(
    names: Iterable<String>,
    builder: com.mojang.brigadier.suggestion.SuggestionsBuilder,
): java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> {
    val typed = builder.remaining.lowercase()
    for (name in names) if (name.lowercase().startsWith(typed)) builder.suggest(name)
    return builder.buildFuture()
}

fun onlinePlayerSuggestions(): com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> =
    com.mojang.brigadier.suggestion.SuggestionProvider { ctx, builder ->
        suggestMatching(ctx.source.server.playerList.players.map { it.gameProfile.name }, builder)
    }

// --- joining

fun resourceId(namespace: String, path: String): ResourceLocation = ResourceLocation(namespace, path)

fun sendCustomPayload(player: ServerPlayer, id: ResourceLocation, payload: Any, write: (FriendlyByteBuf) -> Unit) {
    PayloadRoutes.send(player, id, payload, write)
}

fun authRequired(hostLoader: String): Component =
    Texts.literal(Texts.translatable("hopline.auth.required_loader", hostLoader).string)

fun serverAddress(host: String, port: Int): ServerAddress =
    ServerAddress.fromString(if (':' in host && !host.startsWith("[")) "[$host]:$port" else "$host:$port")

fun otherServerData(name: String, ip: String): ServerData = ServerData(name, ip, false)

fun connectToServer(screen: Screen, mc: Minecraft, address: ServerAddress, data: ServerData) {
    dev.hopline.client.ConnectLogMask.arm(address.ip, address.port)
    mc.setServerData(data)
    // Forge's own way in: it prepares its handshake too
    FMLClientHandler.instance().connectToServer(screen, data)
}

fun validServerIcon(bytes: ByteArray): ByteArray? = bytes
fun markPinged(data: ServerData) {
    data.pinged = true
}

fun markUnreachable(data: ServerData) {
    data.pinged = true
}
