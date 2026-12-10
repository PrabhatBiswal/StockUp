package com.prabhat.stockup.domain

/** A pair on the watchlist. [symbol] is what the feed calls it, e.g. "BTCUSDT". */
data class Instrument(val symbol: String, val name: String) {
    val ticker: String get() = symbol.removeSuffix("USDT")
}

/** Hardcoded. Editing the watchlist is out of scope, see the README. */
val DEFAULT_WATCHLIST = listOf(
    Instrument("BTCUSDT", "Bitcoin"),
    Instrument("ETHUSDT", "Ethereum"),
    Instrument("SOLUSDT", "Solana"),
    Instrument("BNBUSDT", "BNB"),
    Instrument("XRPUSDT", "XRP"),
    Instrument("ADAUSDT", "Cardano"),
    Instrument("DOGEUSDT", "Dogecoin"),
    Instrument("AVAXUSDT", "Avalanche"),
)
