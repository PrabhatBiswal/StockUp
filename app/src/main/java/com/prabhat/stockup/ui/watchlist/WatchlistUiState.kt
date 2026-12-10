package com.prabhat.stockup.ui.watchlist

import androidx.compose.runtime.Immutable
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.domain.MarketSnapshot
import java.util.Locale
import kotlin.math.roundToLong

enum class PriceDirection { UP, DOWN, UNCHANGED }

/**
 * One row, already formatted. It holds only strings, doubles and an enum, so Compose treats
 * it as stable and skips a row whose values didn't change.
 */
data class PriceRowUi(
    val symbol: String,
    val ticker: String,
    val name: String,
    val price: Double? = null,
    val priceText: String = "—",
    /** Which way the last price change went. Used for the flash and the arrow. */
    val direction: PriceDirection = PriceDirection.UNCHANGED,
    /** Change over the last 24 hours in percent, rounded to the two decimals shown. */
    val changePercent: Double? = null,
    val changeText: String = "—",
)

/** [rows] is never mutated once the state is built, so the [Immutable] promise holds. */
@Immutable
data class WatchlistUiState(
    val status: ConnectionStatus = ConnectionStatus.CONNECTING,
    val rows: List<PriceRowUi> = emptyList(),
)

/**
 * Applies a snapshot to the current state. A row that would look the same comes back as the
 * same instance, so Compose skips it.
 */
internal fun WatchlistUiState.updatedWith(snapshot: MarketSnapshot): WatchlistUiState = copy(
    status = snapshot.status,
    rows = rows.map { row ->
        val price = snapshot.prices[row.symbol] ?: return@map row
        val change = snapshot.dayOpens[row.symbol]?.let { open -> percentChange(open, price) }
        if (price == row.price && change == row.changePercent) row else row.withPrice(price, change)
    },
)

private fun PriceRowUi.withPrice(newPrice: Double, change: Double?): PriceRowUi = copy(
    price = newPrice,
    priceText = if (newPrice == price) priceText else formatPrice(newPrice),
    direction = when {
        // No earlier price to compare with, or only the 24h change moved.
        price == null || newPrice == price -> direction
        newPrice > price -> PriceDirection.UP
        else -> PriceDirection.DOWN
    },
    changePercent = change,
    changeText = if (change == null) "—" else formatChange(change),
)

/** Rounded to the two decimals on screen, so a move too small to see isn't a change. */
private fun percentChange(open: Double, price: Double): Double =
    ((price - open) / open * 10_000).roundToLong() / 100.0

/** Cheaper coins get more decimals, otherwise their price steps wouldn't show. */
private fun formatPrice(price: Double): String {
    val decimals = when {
        price >= 10 -> 2
        price >= 1 -> 4
        else -> 5
    }
    return String.format(Locale.US, "%,.${decimals}f", price)
}

/** Always signed, and the minus is U+2212 so it lines up with the plus: "+1.69%", "−0.39%". */
private fun formatChange(percent: Double): String =
    String.format(Locale.US, "%+.2f%%", percent).replace('-', '−')
