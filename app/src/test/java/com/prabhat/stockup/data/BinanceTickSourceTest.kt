package com.prabhat.stockup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BinanceTickSourceTest {

    @Test
    fun `parses a combined-stream aggTrade frame`() {
        // Captured from wss://stream.binance.com:9443/stream?streams=solusdt@aggTrade
        val frame = """{"stream":"solusdt@aggTrade","data":{"e":"aggTrade","E":1796810944555,""" +
            """"s":"SOLUSDT","a":689625658,"p":"60.39000000","q":"1.49500000","f":2117858399,""" +
            """"l":2117858399,"T":1796810944555,"m":false,"M":true}}"""

        assertEquals(FeedEvent.Trade("SOLUSDT", 60.39), parseEvent(frame))
    }

    @Test
    fun `parses the 24h open from a miniTicker frame`() {
        // Captured from wss://stream.binance.com:9443/stream?streams=btcusdt@miniTicker
        val frame = """{"stream":"btcusdt@miniTicker","data":{"e":"24hrMiniTicker","E":1796816428017,""" +
            """"s":"BTCUSDT","c":"48687.11000000","o":"47881.24000000","h":"49242.00000000",""" +
            """"l":"46191.05000000","v":"26312.74471000","q":"1250413954.76804960"}}"""

        assertEquals(FeedEvent.DayOpen("BTCUSDT", 47881.24), parseEvent(frame))
    }

    @Test
    fun `ignores frames it does not understand`() {
        assertNull(parseEvent("""{"result":null,"id":1}"""))
        assertNull(parseEvent("""{"data":{"e":"aggTrade","s":"SOLUSDT","p":"not-a-number"}}"""))
        assertNull(parseEvent("""{"data":{"e":"kline","s":"SOLUSDT"}}"""))
    }

    @Test
    fun `drops prices that cannot be compared or divided by`() {
        assertNull(parseEvent("""{"data":{"e":"aggTrade","s":"SOLUSDT","p":"NaN"}}"""))
        assertNull(parseEvent("""{"data":{"e":"aggTrade","s":"SOLUSDT","p":"-1.0"}}"""))
        // An open of zero would make the 24h change a division by zero.
        assertNull(parseEvent("""{"data":{"e":"24hrMiniTicker","s":"NEWUSDT","o":"0.00000000"}}"""))
        assertNull(parseEvent("not json"))
    }
}
