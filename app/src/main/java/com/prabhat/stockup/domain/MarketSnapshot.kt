package com.prabhat.stockup.domain

enum class ConnectionStatus { CONNECTING, LIVE, RECONNECTING }

/** The feed at one point in time. [dayOpens] is each symbol's price 24 hours earlier. */
data class MarketSnapshot(
    val status: ConnectionStatus = ConnectionStatus.CONNECTING,
    val prices: Map<String, Double> = emptyMap(),
    val dayOpens: Map<String, Double> = emptyMap(),
)
