package com.prabhat.stockup.data

import kotlinx.coroutines.flow.Flow

sealed interface FeedEvent {
    data object Connected : FeedEvent
    data class Trade(val symbol: String, val price: Double) : FeedEvent
}

/**
 * A single connection to a live trade feed. The flow ends, normally or with an error, when
 * that connection drops. Reconnecting is the caller's job, which keeps this easy to fake.
 */
fun interface TickSource {
    fun connect(symbols: List<String>): Flow<FeedEvent>
}
