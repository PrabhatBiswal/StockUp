package com.prabhat.stockup.ui.watchlist

import androidx.compose.runtime.Immutable
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.domain.MarketSnapshot
import java.util.Locale

enum class PriceDirection { UP, DOWN, UNCHANGED }

/**
 * Everything one row draws, already formatted. A data class of strings, a number and an enum
 * is stable, so Compose skips a row whose values did not change.
 */
data class PriceRowUi(
    val symbol: String,
    val ticker: String,
    val name: String,
    val price: Double? = null,
    val priceText: String = "—",
    /** Direction of the most recent price change. */
    val direction: PriceDirection = PriceDirection.UNCHANGED,
)

/** [rows] is never mutated after construction, which is what [Immutable] promises Compose. */
@Immutable
data class WatchlistUiState(
    val status: ConnectionStatus = ConnectionStatus.CONNECTING,
    val rows: List<PriceRowUi> = emptyList(),
)

/**
 * Applies a snapshot to the current state. A row whose price did not move is returned as the
 * same instance, so it stays equal to what is on screen and is not recomposed.
 */
internal fun WatchlistUiState.updatedWith(snapshot: MarketSnapshot): WatchlistUiState = copy(
    status = snapshot.status,
    rows = rows.map { row ->
        val price = snapshot.prices[row.symbol]
        if (price == null || price == row.price) row else row.withPrice(price)
    },
)

private fun PriceRowUi.withPrice(newPrice: Double): PriceRowUi = copy(
    price = newPrice,
    priceText = formatPrice(newPrice),
    direction = when {
        price == null -> PriceDirection.UNCHANGED // first price: nothing to compare with
        newPrice > price -> PriceDirection.UP
        else -> PriceDirection.DOWN
    },
)

/** More decimals for cheaper assets, so the smallest price step is always visible. */
private fun formatPrice(price: Double): String {
    val decimals = when {
        price >= 10 -> 2
        price >= 1 -> 4
        else -> 5
    }
    return String.format(Locale.US, "%,.${decimals}f", price)
}
