// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.api

import dev.hopline.api.net.GameConnections
import io.netty.bootstrap.ServerBootstrap
import io.netty.buffer.ByteBuf
import io.netty.channel.Channel
import io.netty.channel.ChannelFuture
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelInitializer
import io.netty.channel.nio.NioEventLoopGroup
import io.netty.channel.socket.nio.NioServerSocketChannel
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Collections
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.function.Consumer
import kotlin.test.assertEquals

class GameConnectionsTest {
    /** Like Minecraft's: the open ports are in a private list. */
    private class Ports(port: ChannelFuture) {
        @Suppress("unused")
        private val channels: List<ChannelFuture> = Collections.synchronizedList(arrayListOf(port))
    }

    private val seen = LinkedBlockingQueue<String>()

    private inner class Reader(private val name: String) : ChannelInboundHandlerAdapter() {
        override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
            seen.add(name + " " + (msg as ByteBuf).getByte(msg.readerIndex()))
            ctx.fireChannelRead(msg)
        }
    }

    @Test
    fun `a listener's handler reads before the game's and lets it through`() {
        val group = NioEventLoopGroup(1)
        try {
            val port = ServerBootstrap().group(group).channel(NioServerSocketChannel::class.java)
                .childHandler(object : ChannelInitializer<Channel>() {
                    override fun initChannel(ch: Channel) {
                        ch.pipeline().addLast(Reader("game"))
                    }
                }).bind(InetAddress.getLoopbackAddress(), 0).syncUninterruptibly()
            val ports = Ports(port)
            GameConnections.watch(ports)
            GameConnections.watch(ports) // again for the same world: still once per connection
            val address = port.channel().localAddress() as InetSocketAddress
            fun say(byte: Int) = Socket(address.address, address.port).use { it.getOutputStream().write(byte); it.getOutputStream().flush(); Thread.sleep(200) }
            val registration = GameConnections.register(Consumer { it.pipeline().addFirst(Reader("mod")) })
            say(7)
            registration.close()
            say(8)
            assertEquals(listOf("mod 7", "game 7", "game 8"), List(3) { seen.poll(5, TimeUnit.SECONDS) })
            assertEquals(0, seen.size)
        } finally {
            group.shutdownGracefully(0, 1, TimeUnit.SECONDS)
        }
    }
}
