package com.prabhat.stockup.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prabhat.stockup.domain.DefaultWatchlist
import com.prabhat.stockup.domain.Instrument
import com.prabhat.stockup.domain.PriceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class WatchlistViewModel(
    repository: PriceRepository,
    watchlist: List<Instrument> = DefaultWatchlist,
) : ViewModel() {

    // Kept outside the flow so that when the upstream restarts after the app was in the
    // background, rows resume from the last known prices instead of resetting to placeholders.
    private var latest = WatchlistUiState(
        rows = watchlist.map { PriceRowUi(symbol = it.symbol, ticker = it.ticker, name = it.name) },
    )

    val uiState: StateFlow<WatchlistUiState> = repository
        .observeMarket(watchlist.map { it.symbol })
        .map { snapshot -> latest.updatedWith(snapshot).also { latest = it } }
        .stateIn(
            scope = viewModelScope,
            // Nobody collecting for 5 s (app backgrounded, not just rotated) closes the socket.
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = latest,
        )
}
