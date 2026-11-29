package org.fossify.messages.helpers

import android.content.Context
import org.fossify.commons.extensions.getBlockedNumbers
import org.fossify.messages.extensions.getMessages
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.models.Message
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Caches the latest messages of every thread into the local database (first launch).
 *
 * Threads are read in parallel, the blocked-number list is read once, rows are written in large
 * batches, and a thread that fails (bad row, provider error) is skipped instead of cancelling
 * the whole run.
 */
object MessagesPreloader {
    private const val WORKERS = 4
    private const val INSERT_BATCH = 500

    /** @return how many threads failed. [onProgress] gets (done, total) from worker threads. */
    fun run(context: Context, threadIds: List<Long>, onProgress: (done: Int, total: Int) -> Unit): Int {
        val total = threadIds.size
        if (total == 0) return 0

        val blocked = try {
            context.getBlockedNumbers()
        } catch (_: Throwable) {
            ArrayList()
        }
        val done = AtomicInteger(0)
        val failed = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(WORKERS)
        try {
            val tasks = threadIds.map { threadId ->
                Callable {
                    try {
                        val messages = context.getMessages(
                            threadId = threadId,
                            includeScheduledMessages = false,
                            blockedNumbersOverride = blocked,
                        )
                        save(context, messages)
                    } catch (_: Throwable) {
                        failed.incrementAndGet()
                    }
                    onProgress(done.incrementAndGet(), total)
                }
            }
            pool.invokeAll(tasks)
        } finally {
            pool.shutdown()
        }
        return failed.get()
    }

    private fun save(context: Context, messages: List<Message>) {
        messages.chunked(INSERT_BATCH).forEach { chunk ->
            try {
                context.messagesDB.insertMessages(*chunk.toTypedArray())
            } catch (_: Throwable) {
                // one bad row must not lose the whole batch: retry row by row
                chunk.forEach { message ->
                    try {
                        context.messagesDB.insertMessages(message)
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }
}
