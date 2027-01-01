// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.api.net

import dev.hopline.HookRegistration
import dev.hopline.Hopline
import io.netty.channel.Channel
import io.netty.channel.ChannelFuture
import io.netty.channel.ChannelHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.socket.ServerSocketChannel
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Consumer

/** The TCP connections that reach the port of the world shared now, before Minecraft sees them. */
object GameConnections {
    private val listeners = CopyOnWriteArrayList<Consumer<Channel>>()

    /**
     * [listener] gets each new connection before it is registered and before Minecraft adds its handlers: a handler it adds
     * is the first one. It has to let through whatever is not its own, and may do nothing else here.
     */
    @JvmStatic
    fun register(listener: Consumer<Channel>): HookRegistration {
        listeners.addIfAbsent(listener)
        return HookRegistration { listeners.remove(listener) }
    }

    /** Looks at the ports [serverConnection], Minecraft's own list of them, has open. */
    internal fun watch(serverConnection: Any) {
        try {
            ports(serverConnection).forEach { port ->
                if (port.pipeline().get(NAME) == null) port.pipeline().addFirst(NAME, Accepted)
            }
        } catch (e: Exception) {
            Hopline.LOG.warn("Other mods cannot see the connections to this world: {}", e.toString())
        }
    }

    /** Its field has another name in each version and loader: it is the list of Netty futures. */
    internal fun ports(serverConnection: Any): List<Channel> =
        generateSequence<Class<*>>(serverConnection.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }
            .filter { List::class.java.isAssignableFrom(it.type) }
            .flatMap { field ->
                field.isAccessible = true
                val list = field.get(serverConnection) as? List<*> ?: return@flatMap emptySequence<Channel>()
                synchronized(list) { list.toList() }.asSequence().filterIsInstance<ChannelFuture>().map { it.channel() }
            }.filter { it is ServerSocketChannel }.toList()

    private const val NAME = "hopline_accepted"

    @ChannelHandler.Sharable
    private object Accepted : ChannelInboundHandlerAdapter() {
        override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
            if (msg is Channel) {
                for (listener in listeners) {
                    try {
                        listener.accept(msg)
                    } catch (e: Throwable) {
                        Hopline.LOG.warn("A mod failed with a new connection: {}", e.toString())
                    }
                }
            }
            ctx.fireChannelRead(msg)
        }
    }
}
