package com.prabhat.stockup.ui.watchlist

import com.prabhat.stockup.data.FakeTickSource
import com.prabhat.stockup.data.FeedEvent
import com.prabhat.stockup.data.StreamingPriceRepository
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.domain.Instrument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/** Fake ticks go through the real repository, so throttling and direction are tested together. */
@OptIn(ExperimentalCoroutinesApi::class)
class WatchlistViewModelTest {

    private val source = FakeTickSource()
    private val oneWindow = 151.milliseconds

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts with a placeholder row per instrument while connecting`() = runTest {
        val viewModel = startViewModel()

        val state = viewModel.uiState.value
        assertEquals(ConnectionStatus.CONNECTING, state.status)
        assertEquals(listOf("BTC", "ETH"), state.rows.map { it.ticker })
        assertEquals(listOf("—", "—"), state.rows.map { it.priceText })
    }

    @Test
    fun `direction comes from comparing each throttled price with the previous one`() = runTest {
        val viewModel = startViewModel()
        fun btc() = viewModel.uiState.value.rows.first { it.symbol == "BTCUSDT" }

        source.send(FeedEvent.Connected)
        source.send(FeedEvent.Trade("BTCUSDT", 100.0))
        advanceTimeBy(oneWindow)
        assertEquals(ConnectionStatus.LIVE, viewModel.uiState.value.status)
        assertEquals("100.00", btc().priceText)
        assertEquals(PriceDirection.UNCHANGED, btc().direction) // nothing to compare with yet

        // A dip and a recovery inside one window: the UI only ever sees the net move.
        source.send(FeedEvent.Trade("BTCUSDT", 99.0))
        source.send(FeedEvent.Trade("BTCUSDT", 101.5))
        advanceTimeBy(oneWindow)
        assertEquals("101.50", btc().priceText)
        assertEquals(PriceDirection.UP, btc().direction)

        source.send(FeedEvent.Trade("BTCUSDT", 101.0))
        advanceTimeBy(oneWindow)
        assertEquals(PriceDirection.DOWN, btc().direction)
    }

    @Test
    fun `rows whose price did not move keep the same instance`() = runTest {
        val viewModel = startViewModel()
        fun row(symbol: String) = viewModel.uiState.value.rows.first { it.symbol == symbol }

        source.send(FeedEvent.Trade("BTCUSDT", 100.0))
        source.send(FeedEvent.Trade("ETHUSDT", 50.0))
        advanceTimeBy(oneWindow)
        val btcBefore = row("BTCUSDT")

        source.send(FeedEvent.Trade("BTCUSDT", 100.0)) // traded again at the same price
        source.send(FeedEvent.Trade("ETHUSDT", 51.0))
        advanceTimeBy(oneWindow)

        assertSame(btcBefore, row("BTCUSDT"))
        assertEquals(PriceDirection.UP, row("ETHUSDT").direction)
    }

    @Test
    fun `24h change is the live price against the 24h open`() = runTest {
        val viewModel = startViewModel()
        fun btc() = viewModel.uiState.value.rows.first { it.symbol == "BTCUSDT" }

        source.send(FeedEvent.Trade("BTCUSDT", 101.69))
        advanceTimeBy(oneWindow)
        assertEquals("—", btc().changeText) // no baseline yet

        source.send(FeedEvent.DayOpen("BTCUSDT", 100.0))
        advanceTimeBy(oneWindow)
        assertEquals("+1.69%", btc().changeText)
        assertEquals(PriceDirection.UNCHANGED, btc().direction) // the price itself did not move

        source.send(FeedEvent.Trade("BTCUSDT", 99.61))
        advanceTimeBy(oneWindow)
        assertEquals("−0.39%", btc().changeText)
        assertEquals(PriceDirection.DOWN, btc().direction)

        // A shift in the baseline too small to show leaves the row untouched.
        val before = btc()
        source.send(FeedEvent.DayOpen("BTCUSDT", 100.0001))
        advanceTimeBy(oneWindow)
        assertSame(before, btc())
    }

    private fun TestScope.startViewModel(): WatchlistViewModel {
        val repository = StreamingPriceRepository(
            source = source,
            sampleInterval = 150.milliseconds,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val viewModel = WatchlistViewModel(
            repository = repository,
            watchlist = listOf(Instrument("BTCUSDT", "Bitcoin"), Instrument("ETHUSDT", "Ethereum")),
        )
        // WhileSubscribed only connects once someone collects, as the screen would.
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }
}
