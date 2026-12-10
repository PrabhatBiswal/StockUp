package com.prabhat.stockup.domain

import kotlinx.coroutines.flow.Flow

interface PriceRepository {
    /**
     * Cold flow of live prices for [symbols]. Collecting opens the feed and cancelling closes
     * it. Snapshots are throttled, and the flow reconnects on its own, so it never completes.
     */
    fun observeMarket(symbols: List<String>): Flow<MarketSnapshot>
}
