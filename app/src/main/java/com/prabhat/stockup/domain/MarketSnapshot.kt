package com.prabhat.stockup.domain

enum class ConnectionStatus { CONNECTING, LIVE, RECONNECTING }

/** The feed at one instant: connection health plus the latest known price per symbol. */
data class MarketSnapshot(
    val status: ConnectionStatus = ConnectionStatus.CONNECTING,
    val prices: Map<String, Double> = emptyMap(),
)
