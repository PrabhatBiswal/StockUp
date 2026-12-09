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

/** Binance public combined stream of aggregated trades. Needs no API key. */
class BinanceTickSource(private val client: OkHttpClient) : TickSource {

    override fun connect(symbols: List<String>): Flow<FeedEvent> = callbackFlow {
        val streams = symbols.joinToString("/") { "${it.lowercase()}@aggTrade" }
        val request = Request.Builder().url("$BASE_URL?streams=$streams").build()

        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(FeedEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseTrade(text)?.let { trySend(it) }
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
        // OkHttp's reader thread must never block. If the collector falls behind, drop the
        // oldest ticks: a stale price is corrected by the next trade for that symbol.
        .buffer(capacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private companion object {
        const val BASE_URL = "wss://stream.binance.com:9443/stream"
        const val NORMAL_CLOSURE = 1000
    }
}

@Serializable
private class StreamFrame(val data: AggTrade)

@Serializable
private class AggTrade(
    @SerialName("s") val symbol: String,
    @SerialName("p") val price: String,
)

private val json = Json { ignoreUnknownKeys = true }

/** Returns null for frames that are not trades, so one bad frame cannot kill the stream. */
internal fun parseTrade(text: String): FeedEvent.Trade? = try {
    val trade = json.decodeFromString<StreamFrame>(text).data
    FeedEvent.Trade(trade.symbol, trade.price.toDouble())
} catch (_: IllegalArgumentException) { // SerializationException and NumberFormatException
    null
}
