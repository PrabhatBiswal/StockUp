package com.prabhat.stockup.domain

import kotlinx.coroutines.flow.Flow

interface PriceRepository {
    /**
     * Live prices for [symbols] as a cold stream: collecting opens the feed and cancelling
     * closes it. Snapshots arrive at a bounded rate, not once per trade, and the stream
     * reconnects by itself, so it never completes.
     */
    fun observeMarket(symbols: List<String>): Flow<MarketSnapshot>
}
