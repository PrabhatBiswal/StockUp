package com.prabhat.stockup.data

import kotlinx.coroutines.flow.Flow

sealed interface FeedEvent {
    data object Connected : FeedEvent
    data class Trade(val symbol: String, val price: Double) : FeedEvent

    /** Price at the start of the rolling 24 hour window, the baseline for the 24h change. */
    data class DayOpen(val symbol: String, val price: Double) : FeedEvent
}

/**
 * One connection to a market feed. The flow completes or throws when that connection drops.
 * Reconnecting is left to the caller, so tests can pass in a fake.
 */
fun interface TickSource {
    fun connect(symbols: List<String>): Flow<FeedEvent>
}
