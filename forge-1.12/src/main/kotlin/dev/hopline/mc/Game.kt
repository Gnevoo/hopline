// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mc

import com.mojang.brigadier.CommandDispatcher
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ServerAddress
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.ServerList
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.renderer.texture.ITextureObject
import net.minecraft.client.renderer.texture.TextureManager
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.command.ICommandSender
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraft.nbt.NBTTagCompound
import net.minecraft.network.NetHandlerPlayServer
import net.minecraft.network.Packet
import net.minecraft.network.PacketBuffer
import net.minecraft.server.MinecraftServer
import net.minecraft.server.integrated.IntegratedServer
import net.minecraft.server.management.PlayerList
import net.minecraft.util.ResourceLocation
import net.minecraft.util.Session
import net.minecraft.util.text.TextFormatting
import net.minecraft.world.WorldServer
import net.minecraft.world.storage.WorldInfo
import java.io.File
import java.nio.file.Path
import java.util.UUID

// Modern names for 1.12.2's game classes (see names.txt).

typealias FriendlyByteBuf = PacketBuffer
typealias ServerPlayer = EntityPlayerMP
typealias CompoundTag = NBTTagCompound
typealias ClientboundContainerAckPacket = net.minecraft.network.play.server.SPacketConfirmTransaction

// --- client

val Minecraft.user: Session get() = session
val Session.name: String get() = username
val Minecraft.level: WorldClient? get() = world
val Minecraft.font: Font get() = fontRenderer
val Minecraft.gameDirectory: File get() = gameDir
val Minecraft.singleplayerServer: IntegratedServer? get() = integratedServer
fun Minecraft.execute(task: () -> Unit) {
    addScheduledTask { task() }
}

fun Minecraft.execute(task: Runnable) {
    addScheduledTask(task)
}

/** The clipboard, where modern versions keep it. */
object KeyboardHandler {
    var clipboard: String
        get() = net.minecraft.client.gui.GuiScreen.getClipboardString()
        set(text) = net.minecraft.client.gui.GuiScreen.setClipboardString(text)
}

@Suppress("UnusedReceiverParameter")
val Minecraft.keyboardHandler: KeyboardHandler get() = KeyboardHandler

fun TextureManager.register(id: ResourceLocation, texture: ITextureObject) {
    loadTexture(id, texture)
}

/** Deletes the texture and makes it forget its number, so that a second call cannot delete another one. */
fun ITextureObject.close() {
    (this as? net.minecraft.client.renderer.texture.AbstractTexture)?.deleteGlTexture()
}

// --- server list

var ServerData.name: String
    get() = serverName.orEmpty()
    set(value) {
        serverName = value
    }
var ServerData.ip: String
    get() = serverIP.orEmpty()
    set(value) {
        serverIP = value
    }
val ServerAddress.host: String get() = ip

val net.minecraft.client.gui.GuiMultiplayer.servers: ServerList get() = serverList

fun ServerList.load() = loadServerList()
fun ServerList.save() = saveServerList()
fun ServerList.size(): Int = countServers()
fun ServerList.get(index: Int): ServerData = getServerData(index)
fun ServerList.add(data: ServerData) = addServerData(data)

// --- server

/** What the mixin on the integrated server remembers about its LAN port. */
interface LanServer {
    fun `hopline$lanPort`(): Int
}

fun MinecraftServer.execute(task: () -> Unit) {
    addScheduledTask { task() }
}

fun MinecraftServer.usesAuthentication(): Boolean = isServerInOnlineMode
fun MinecraftServer.setUsesAuthentication(on: Boolean) = setOnlineMode(on)

val IntegratedServer.isPublished: Boolean get() = public
val IntegratedServer.port: Int get() = (this as LanServer).`hopline$lanPort`()
val IntegratedServer.defaultGameType: net.minecraft.world.GameType get() = gameType
val MinecraftServer.worldData: WorldInfo get() = getWorld(0).worldInfo
val WorldInfo.levelName: String get() = worldName

enum class LevelResource(val path: String) { ROOT("."), PLAYER_DATA_DIR("playerdata") }

/** Called while the server object is being created too: the folder is known from its name, not from its worlds. */
fun MinecraftServer.getWorldPath(which: LevelResource): Path =
    Minecraft.getMinecraft().saveLoader.getFile(folderName, which.path).toPath().normalize()

fun PlayerList.getPlayerByName(name: String): EntityPlayerMP? = getPlayerByUsername(name)
fun PlayerList.getPlayer(id: UUID): EntityPlayerMP? = getPlayerByUUID(id)
val EntityPlayerMP.uuid: UUID get() = uniqueID
fun EntityPlayerMP.serverLevel(): WorldServer = serverWorld
val NetHandlerPlayServer.connection: net.minecraft.network.NetworkManager get() = netManager
val net.minecraft.server.MinecraftServer.connection: net.minecraft.network.NetworkSystem? get() = networkSystem
fun NetHandlerPlayServer.send(packet: Packet<*>) = sendPacket(packet)

// --- data

fun PacketBuffer.writeUtf(text: String): PacketBuffer = writeString(text)
fun PacketBuffer.writeUtf(text: String, max: Int): PacketBuffer {
    require(text.length <= max) { "Text too long (${text.length} > $max)" }
    return writeString(text)
}
fun PacketBuffer.readUtf(max: Int = 32767): String = readString(max)
fun PacketBuffer.writeUUID(id: UUID): PacketBuffer = writeUniqueId(id)
fun PacketBuffer.readUUID(): UUID = readUniqueId()
fun NBTTagCompound.contains(key: String): Boolean = hasKey(key)

// --- commands: Brigadier (bundled) on top of 1.12.2's own command system

/** Who runs a command, for Brigadier. */
class CommandSourceStack(val sender: ICommandSender, val server: MinecraftServer) {
    fun sendSuccess(text: Component) = sender.sendMessage(text)
    fun sendFailure(text: Component) = sender.sendMessage(text.copy().withStyle(TextFormatting.RED))
}

object Commands {
    fun literal(name: String): com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> =
        com.mojang.brigadier.builder.LiteralArgumentBuilder.literal(name)

    fun <T> argument(name: String, type: com.mojang.brigadier.arguments.ArgumentType<T>): com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, T> =
        com.mojang.brigadier.builder.RequiredArgumentBuilder.argument(name, type)
}

/** One of Hopline's Brigadier commands as a 1.12.2 command that everybody may run (they check permissions themselves). */
class BrigadierCommand(private val command: String, register: (CommandDispatcher<CommandSourceStack>) -> Unit) :
    net.minecraft.command.CommandBase() {
    private val dispatcher = CommandDispatcher<CommandSourceStack>().also(register)

    override fun getName(): String = command
    override fun getUsage(sender: ICommandSender): String =
        dispatcher.getAllUsage(dispatcher.root, null, false).joinToString("  ") { "/$it" }

    override fun checkPermission(server: MinecraftServer, sender: ICommandSender): Boolean = true

    override fun execute(server: MinecraftServer, sender: ICommandSender, args: Array<out String>) {
        try {
            dispatcher.execute(line(args), CommandSourceStack(sender, server))
        } catch (_: com.mojang.brigadier.exceptions.CommandSyntaxException) {
            throw net.minecraft.command.WrongUsageException(getUsage(sender).replace("%", "%%"))
        }
    }

    override fun getTabCompletions(
        server: MinecraftServer,
        sender: ICommandSender,
        args: Array<out String>,
        targetPos: net.minecraft.util.math.BlockPos?,
    ): List<String> {
        val parsed = dispatcher.parse(line(args), CommandSourceStack(sender, server))
        return dispatcher.getCompletionSuggestions(parsed).getNow(null)?.list?.map { it.text }.orEmpty()
    }

    private fun line(args: Array<out String>): String = (listOf(command) + args).joinToString(" ")
}

// --- server list texts: plain strings with colour codes on 1.12.2

var ServerData.motd: Component?
    get() = serverMOTD?.let { net.minecraft.util.text.TextComponentString(it) }
    set(value) {
        serverMOTD = value?.formattedText
    }
var ServerData.status: Component?
    get() = populationInfo?.let { net.minecraft.util.text.TextComponentString(it) }
    set(value) {
        populationInfo = value?.formattedText
    }
var ServerData.ping: Long
    get() = pingToServer
    set(value) {
        pingToServer = value
    }
