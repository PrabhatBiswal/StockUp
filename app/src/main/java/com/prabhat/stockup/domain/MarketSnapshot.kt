package com.prabhat.stockup.domain

enum class ConnectionStatus { CONNECTING, LIVE, RECONNECTING }

/**
 * The feed at one instant: connection health, the latest known price per symbol, and the price
 * each symbol had 24 hours earlier.
 */
data class MarketSnapshot(
    val status: ConnectionStatus = ConnectionStatus.CONNECTING,
    val prices: Map<String, Double> = emptyMap(),
    val dayOpens: Map<String, Double> = emptyMap(),
)
