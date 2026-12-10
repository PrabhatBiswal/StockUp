package com.prabhat.stockup.data

import com.prabhat.stockup.domain.ConnectionStatus.LIVE
import com.prabhat.stockup.domain.ConnectionStatus.RECONNECTING
import com.prabhat.stockup.domain.MarketSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class StreamingPriceRepositoryTest {

    private val symbols = listOf("BTCUSDT", "ETHUSDT")

    @Test
    fun `a burst of trades becomes one snapshot carrying the latest price per symbol`() = runTest {
        val source = FakeTickSource()
        val snapshots = collectSnapshots(source)

        source.send(FeedEvent.Connected)
        repeat(100) { source.send(FeedEvent.Trade("BTCUSDT", 100.0 + it)) }
        source.send(FeedEvent.Trade("ETHUSDT", 50.0))
        source.send(FeedEvent.DayOpen("BTCUSDT", 190.0))
        advanceTimeBy(151.milliseconds)

        assertEquals(
            listOf(
                MarketSnapshot(
                    status = LIVE,
                    prices = mapOf("BTCUSDT" to 199.0, "ETHUSDT" to 50.0),
                    dayOpens = mapOf("BTCUSDT" to 190.0),
                ),
            ),
            snapshots,
        )
    }

    @Test
    fun `a quiet feed emits nothing`() = runTest {
        val source = FakeTickSource()
        val snapshots = collectSnapshots(source)

        source.send(FeedEvent.Connected)
        source.send(FeedEvent.Trade("BTCUSDT", 100.0))
        advanceTimeBy(151.milliseconds)
        advanceTimeBy(1_000.milliseconds)

        assertEquals(1, snapshots.size)
    }

    @Test
    fun `a dropped connection keeps the prices, reports RECONNECTING, then recovers`() = runTest {
        val source = FakeTickSource()
        val snapshots = collectSnapshots(source)
        source.send(FeedEvent.Connected)
        source.send(FeedEvent.Trade("BTCUSDT", 100.0))
        advanceTimeBy(151.milliseconds)

        source.disconnect(IOException("network lost"))
        advanceTimeBy(150.milliseconds)

        assertEquals(MarketSnapshot(RECONNECTING, mapOf("BTCUSDT" to 100.0)), snapshots.last())
        assertEquals(1, source.connectCount)

        advanceTimeBy(1_000.milliseconds) // first backoff step
        source.send(FeedEvent.Connected)
        advanceTimeBy(150.milliseconds)

        assertEquals(2, source.connectCount)
        assertEquals(MarketSnapshot(LIVE, mapOf("BTCUSDT" to 100.0)), snapshots.last())
    }

    @Test
    fun `backoff doubles while the feed keeps failing`() = runTest {
        val attemptTimes = mutableListOf<Long>()
        val alwaysFailing = TickSource {
            flow {
                attemptTimes += currentTime
                throw IOException("unreachable")
            }
        }
        collectSnapshots(alwaysFailing)

        advanceTimeBy(8_000.milliseconds)

        assertEquals(listOf(0L, 1_000L, 3_000L, 7_000L), attemptTimes)
    }

    private fun TestScope.collectSnapshots(source: TickSource): List<MarketSnapshot> {
        val repository = StreamingPriceRepository(
            source = source,
            sampleInterval = 150.milliseconds,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val snapshots = mutableListOf<MarketSnapshot>()
        backgroundScope.launch { repository.observePrices(symbols).toList(snapshots) }
        return snapshots
    }
}
