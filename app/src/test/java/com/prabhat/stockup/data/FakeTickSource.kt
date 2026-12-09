package com.prabhat.stockup.data

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** A feed the test drives by hand: push events with [send], cut the line with [disconnect]. */
class FakeTickSource : TickSource {
    var connectCount = 0
        private set

    private var connection = Channel<FeedEvent>(Channel.UNLIMITED)

    override fun connect(symbols: List<String>): Flow<FeedEvent> = flow {
        connectCount++
        emitAll(connection)
    }

    fun send(event: FeedEvent) {
        connection.trySend(event)
    }

    fun disconnect(cause: Throwable? = null) {
        val dropped = connection
        connection = Channel(Channel.UNLIMITED)
        dropped.close(cause)
    }
}
