package com.prabhat.stockup.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prabhat.stockup.domain.DEFAULT_WATCHLIST
import com.prabhat.stockup.domain.Instrument
import com.prabhat.stockup.domain.PriceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class WatchlistViewModel(
    repository: PriceRepository,
    watchlist: List<Instrument> = DEFAULT_WATCHLIST,
) : ViewModel() {

    // Lives outside the flow. When the upstream restarts after the app comes back from the
    // background, rows carry on from the last known prices and don't reset to dashes.
    private var latest = WatchlistUiState(
        rows = watchlist.map { PriceRowUi(symbol = it.symbol, ticker = it.ticker, name = it.name) },
    )

    val uiState: StateFlow<WatchlistUiState> = repository
        .observePrices(watchlist.map { it.symbol })
        .map { snapshot -> latest.updatedWith(snapshot).also { latest = it } }
        .stateIn(
            scope = viewModelScope,
            // 5 s with no collector closes the socket. A rotation is quicker than that,
            // going to the background isn't.
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = latest,
        )
}
