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
import net.minecraft.command.ICommandSender
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraft.nbt.NBTTagCompound
import net.minecraft.network.NetHandlerPlayServer
import net.minecraft.network.Packet
import net.minecraft.network.PacketBuffer
import net.minecraft.server.MinecraftServer
import net.minecraft.server.integrated.IntegratedServer
import net.minecraft.server.management.ServerConfigurationManager
import net.minecraft.util.ResourceLocation
import net.minecraft.util.Session
import net.minecraft.util.ChatComponentText
import net.minecraft.util.EnumChatFormatting
import net.minecraft.world.WorldServer
import net.minecraft.world.storage.WorldInfo
import java.io.File
import java.nio.file.Path
import java.util.UUID

// Modern names for 1.7.10's game classes (see names.txt).

typealias FriendlyByteBuf = PacketBuffer
typealias ServerPlayer = EntityPlayerMP
typealias CompoundTag = NBTTagCompound
typealias ClientboundContainerAckPacket = net.minecraft.network.play.server.S32PacketConfirmTransaction

// --- client

val Minecraft.user: Session get() = session
val Session.name: String get() = username
val Minecraft.level: WorldClient? get() = theWorld
val Minecraft.player: net.minecraft.client.entity.EntityClientPlayerMP? get() = thePlayer
val Minecraft.font: Font get() = fontRenderer
val Minecraft.gameDirectory: File get() = mcDataDir
val Minecraft.singleplayerServer: IntegratedServer? get() = integratedServer
fun Minecraft.execute(task: () -> Unit) {
    func_152344_a { task() }
}

fun Minecraft.execute(task: Runnable) {
    func_152344_a(task)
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
var ServerData.version: Int
    get() = field_82821_f
    set(value) {
        field_82821_f = value
    }

/** The names shown over the player count. */
var ServerData.playerList: String?
    get() = field_147412_i
    set(value) {
        field_147412_i = value
    }
val ServerAddress.host: String get() = ip

val net.minecraft.client.gui.GuiMultiplayer.servers: ServerList get() = func_146795_p()

fun ServerList.load() = loadServerList()
fun ServerList.save() = saveServerList()
fun ServerList.size(): Int = countServers()
fun ServerList.get(index: Int): ServerData = getServerData(index)
fun ServerList.add(data: ServerData) = addServerData(data)

// --- server

/** What the mixin on the server adds: 1.7.10 has nowhere to leave work for the server thread. */
interface ServerTasks {
    fun `hopline$execute`(task: Runnable)
    fun `hopline$runTasks`()
}

/** What the mixin on the integrated server remembers about its LAN port. */
interface LanServer {
    fun `hopline$lanPort`(): Int
}

/** At once when called on the server thread, otherwise at the start of its next tick, also while the game is paused. */
fun MinecraftServer.execute(task: () -> Unit) = execute(Runnable { task() })
fun MinecraftServer.execute(task: Runnable) = (this as ServerTasks).`hopline$execute`(task)

fun MinecraftServer.usesAuthentication(): Boolean = isServerInOnlineMode
fun MinecraftServer.setUsesAuthentication(on: Boolean) = setOnlineMode(on)

val IntegratedServer.isPublished: Boolean get() = public
val IntegratedServer.port: Int get() = (this as LanServer).`hopline$lanPort`()
val IntegratedServer.defaultGameType: net.minecraft.world.WorldSettings.GameType get() = gameType
val MinecraftServer.worldData: WorldInfo get() = worldServerForDimension(0).worldInfo
val WorldInfo.levelName: String get() = worldName

enum class LevelResource(val path: String) { ROOT("."), PLAYER_DATA_DIR("playerdata") }

/** Called while the server object is being created too: the folder is known from its name, not from its worlds. */
fun MinecraftServer.getWorldPath(which: LevelResource): Path =
    cpw.mods.fml.client.FMLClientHandler.instance().savesDirectory.toPath().resolve(folderName).resolve(which.path).normalize()

val MinecraftServer.playerList: ServerConfigurationManager get() = configurationManager

@Suppress("UNCHECKED_CAST")
val ServerConfigurationManager.players: List<EntityPlayerMP> get() = playerEntityList as List<EntityPlayerMP>
fun ServerConfigurationManager.getPlayerByName(name: String): EntityPlayerMP? = func_152612_a(name)
fun ServerConfigurationManager.getPlayer(id: UUID): EntityPlayerMP? = players.firstOrNull { it.uniqueID == id }
val EntityPlayerMP.connection: NetHandlerPlayServer get() = playerNetServerHandler
val EntityPlayerMP.uuid: UUID get() = uniqueID
fun EntityPlayerMP.serverLevel(): WorldServer = serverForPlayer
val NetHandlerPlayServer.connection: net.minecraft.network.NetworkManager get() = netManager
fun NetHandlerPlayServer.send(packet: Packet) = sendPacket(packet)

/** Vanilla's kick takes plain text only; the guest's game has to get the text with its key. */
fun NetHandlerPlayServer.disconnect(reason: Component) {
    netManager.scheduleOutboundPacket(
        net.minecraft.network.play.server.S40PacketDisconnect(reason),
        io.netty.util.concurrent.GenericFutureListener<io.netty.util.concurrent.Future<Any?>> { netManager.closeChannel(reason) },
    )
    netManager.disableAutoRead()
}

// --- data

fun PacketBuffer.writeUtf(text: String): PacketBuffer = apply { writeStringToBuffer(text) }
fun PacketBuffer.writeUtf(text: String, max: Int): PacketBuffer {
    require(text.length <= max) { "Text too long (${text.length} > $max)" }
    return writeUtf(text)
}
fun PacketBuffer.readUtf(max: Int = 32767): String = readStringFromBuffer(max)
fun PacketBuffer.writeUUID(id: UUID): PacketBuffer = apply {
    writeLong(id.mostSignificantBits)
    writeLong(id.leastSignificantBits)
}
fun PacketBuffer.readUUID(): UUID = UUID(readLong(), readLong())
fun PacketBuffer.writeByteArray(bytes: ByteArray): PacketBuffer = apply {
    writeVarIntToBuffer(bytes.size)
    writeBytes(bytes)
}

fun PacketBuffer.readByteArray(max: Int = readableBytes()): ByteArray {
    val size = readVarIntFromBuffer()
    if (size !in 0..minOf(max, readableBytes())) throw io.netty.handler.codec.DecoderException("ByteArray with size $size is bigger than allowed $max")
    return ByteArray(size).also(::readBytes)
}
fun NBTTagCompound.contains(key: String): Boolean = hasKey(key)

// --- commands: Brigadier (bundled) on top of 1.7.10's own command system

/** Who runs a command, for Brigadier. */
class CommandSourceStack(val sender: ICommandSender, val server: MinecraftServer) {
    fun sendSuccess(text: Component) = sender.addChatMessage(text)
    fun sendFailure(text: Component) = sender.addChatMessage(text.copy().withStyle(EnumChatFormatting.RED))
}

object Commands {
    fun literal(name: String): com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> =
        com.mojang.brigadier.builder.LiteralArgumentBuilder.literal(name)

    fun <T> argument(name: String, type: com.mojang.brigadier.arguments.ArgumentType<T>): com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, T> =
        com.mojang.brigadier.builder.RequiredArgumentBuilder.argument(name, type)
}

/** One of Hopline's Brigadier commands as a 1.7.10 command that everybody may run (they check permissions themselves). */
class BrigadierCommand(private val command: String, register: (CommandDispatcher<CommandSourceStack>) -> Unit) :
    net.minecraft.command.CommandBase() {
    private val dispatcher = CommandDispatcher<CommandSourceStack>().also(register)

    override fun getCommandName(): String = command
    override fun getCommandUsage(sender: ICommandSender): String =
        dispatcher.getAllUsage(dispatcher.root, null, false).joinToString("  ") { "/$it" }

    override fun canCommandSenderUseCommand(sender: ICommandSender): Boolean = true

    override fun processCommand(sender: ICommandSender, args: Array<out String>) {
        try {
            dispatcher.execute(line(args), CommandSourceStack(sender, MinecraftServer.getServer()))
        } catch (_: com.mojang.brigadier.exceptions.CommandSyntaxException) {
            throw net.minecraft.command.WrongUsageException(getCommandUsage(sender).replace("%", "%%"))
        }
    }

    override fun addTabCompletionOptions(sender: ICommandSender, args: Array<out String>): List<String> {
        val parsed = dispatcher.parse(line(args), CommandSourceStack(sender, MinecraftServer.getServer()))
        return dispatcher.getCompletionSuggestions(parsed).getNow(null)?.list?.map { it.text }.orEmpty()
    }

    private fun line(args: Array<out String>): String = (listOf(command) + args).joinToString(" ")
}

// --- server list texts: plain strings with colour codes on 1.7.10

var ServerData.motd: Component?
    get() = serverMOTD?.let { ChatComponentText(it) }
    set(value) {
        serverMOTD = value?.formattedText
    }
var ServerData.status: Component?
    get() = populationInfo?.let { ChatComponentText(it) }
    set(value) {
        populationInfo = value?.formattedText
    }
var ServerData.ping: Long
    get() = pingToServer
    set(value) {
        pingToServer = value
    }
