// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.java8

import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private val timer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "Hopline-timeouts").apply { isDaemon = true } }

private fun <T> CompletableFuture<T>.after(time: Long, unit: TimeUnit, action: () -> Unit): CompletableFuture<T> {
    val task = timer.schedule(action, time, unit)
    whenComplete { _, _ -> task.cancel(false) }
    return this
}

/** CompletableFuture.orTimeout, which Java only has from version 9 on. */
internal fun <T> CompletableFuture<T>.orTimeout(time: Long, unit: TimeUnit): CompletableFuture<T> =
    after(time, unit) { completeExceptionally(TimeoutException()) }

/** CompletableFuture.completeOnTimeout, which Java only has from version 9 on. */
internal fun <T> CompletableFuture<T>.completeOnTimeout(value: T, time: Long, unit: TimeUnit): CompletableFuture<T> =
    after(time, unit) { complete(value) }
