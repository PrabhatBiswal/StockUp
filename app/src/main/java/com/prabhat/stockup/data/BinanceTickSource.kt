package com.prabhat.stockup.data

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException

/**
 * Binance's public combined stream, which needs no API key. For each symbol we subscribe to
 * aggTrade for the live price and miniTicker for the 24h open (it arrives about once a second).
 */
class BinanceTickSource(private val client: OkHttpClient) : TickSource {

    override fun connect(symbols: List<String>): Flow<FeedEvent> = callbackFlow {
        val streams = symbols.joinToString("/") {
            val symbol = it.lowercase()
            "$symbol@aggTrade/$symbol@miniTicker"
        }
        val request = Request.Builder().url("$BASE_URL?streams=$streams").build()

        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(FeedEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseEvent(text)?.let { trySend(it) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE, null)
                this@callbackFlow.close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val status = response?.let { " (HTTP ${it.code})" }.orEmpty()
                this@callbackFlow.close(IOException("Binance stream failed$status", t))
            }
        })

        awaitClose { socket.cancel() }
    }
        // OkHttp's reader thread must not block. If the collector falls behind we drop the
        // oldest ticks, since the next trade for that symbol fixes the price anyway.
        .buffer(capacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private companion object {
        const val BASE_URL = "wss://stream.binance.com:9443/stream"
        const val NORMAL_CLOSURE = 1000
    }
}

@Serializable
private class StreamFrame(val data: Payload)

/** One class for both stream types. A trade fills [price], a mini ticker fills [open]. */
@Serializable
private class Payload(
    @SerialName("e") val type: String,
    @SerialName("s") val symbol: String,
    @SerialName("p") val price: String? = null,
    @SerialName("o") val open: String? = null,
)

private val json = Json { ignoreUnknownKeys = true }

/** Null for anything we can't parse, so one bad frame doesn't kill the stream. */
internal fun parseEvent(text: String): FeedEvent? = try {
    val data = json.decodeFromString<StreamFrame>(text).data
    when (data.type) {
        "aggTrade" -> data.price?.toPrice()?.let { FeedEvent.Trade(data.symbol, it) }
        "24hrMiniTicker" -> data.open?.toPrice()?.let { FeedEvent.DayOpen(data.symbol, it) }
        else -> null
    }
} catch (_: IllegalArgumentException) { // covers SerializationException and NumberFormatException
    null
}

/**
 * toDouble() accepts "NaN" and "Infinity", and a pair with no trades in 24 hours reports an
 * open of zero. We can't compare or divide by any of those, so they are dropped here.
 */
private fun String.toPrice(): Double? = toDouble().takeIf { it.isFinite() && it > 0 }
