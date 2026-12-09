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

        assertEquals(FeedEvent.Trade("SOLUSDT", 60.39), parseTrade(frame))
    }

    @Test
    fun `ignores frames that are not trades`() {
        assertNull(parseTrade("""{"result":null,"id":1}"""))
        assertNull(parseTrade("""{"data":{"s":"SOLUSDT","p":"not-a-number"}}"""))
        assertNull(parseTrade("not json"))
    }
}
