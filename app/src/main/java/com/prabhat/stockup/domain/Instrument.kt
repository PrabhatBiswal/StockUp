package com.prabhat.stockup.domain

/** A tradable pair on the watchlist. [symbol] is the feed's identifier, e.g. "BTCUSDT". */
data class Instrument(val symbol: String, val name: String) {
    val ticker: String get() = symbol.removeSuffix("USDT")
}

/** The watchlist is fixed: adding and removing symbols is out of scope (see README). */
val DefaultWatchlist = listOf(
    Instrument("BTCUSDT", "Bitcoin"),
    Instrument("ETHUSDT", "Ethereum"),
    Instrument("SOLUSDT", "Solana"),
    Instrument("BNBUSDT", "BNB"),
    Instrument("XRPUSDT", "XRP"),
    Instrument("ADAUSDT", "Cardano"),
    Instrument("DOGEUSDT", "Dogecoin"),
    Instrument("AVAXUSDT", "Avalanche"),
)
