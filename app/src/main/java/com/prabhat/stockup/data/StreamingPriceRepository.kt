package com.prabhat.stockup.data

import android.util.Log
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.domain.MarketSnapshot
import com.prabhat.stockup.domain.PriceRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.sample
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Throttles the trade feed before it reaches the UI.
 *
 * Each trade updates a per-symbol price map, and the latest map goes out at most once per
 * [sampleInterval], so a burst of a few hundred trades is one UI update. When the connection
 * drops it reconnects with exponential backoff.
 */
class StreamingPriceRepository(
    private val source: TickSource,
    private val sampleInterval: Duration = 150.milliseconds,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : PriceRepository {

    @OptIn(FlowPreview::class)
    override fun observePrices(symbols: List<String>): Flow<MarketSnapshot> = flow {
        var snapshot = MarketSnapshot()
        var failedAttempts = 0

        while (true) {
            source.connect(symbols)
                .catch { Log.w(TAG, "Feed dropped, will reconnect", it) }
                .collect { event ->
                    snapshot = when (event) {
                        FeedEvent.Connected -> {
                            failedAttempts = 0
                            snapshot.copy(status = ConnectionStatus.LIVE)
                        }
                        is FeedEvent.Trade ->
                            snapshot.copy(prices = snapshot.prices + (event.symbol to event.price))
                        is FeedEvent.DayOpen ->
                            snapshot.copy(dayOpens = snapshot.dayOpens + (event.symbol to event.price))
                    }
                    emit(snapshot)
                }

            // Connection ended. Keep the last prices on screen while we retry.
            snapshot = snapshot.copy(status = ConnectionStatus.RECONNECTING)
            emit(snapshot)
            delay(backoff(failedAttempts++))
        }
    }
        .sample(sampleInterval)
        .flowOn(dispatcher)

    /** 1s, 2s, 4s, 8s, 16s, then 30s. */
    private fun backoff(failedAttempts: Int): Duration =
        (1.seconds * (1 shl failedAttempts.coerceAtMost(5))).coerceAtMost(30.seconds)

    private companion object {
        const val TAG = "PriceRepository"
    }
}
