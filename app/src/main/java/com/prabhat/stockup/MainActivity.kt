package com.prabhat.stockup

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.prabhat.stockup.data.BinanceTickSource
import com.prabhat.stockup.data.StreamingPriceRepository
import com.prabhat.stockup.ui.theme.StockUpTheme
import com.prabhat.stockup.ui.watchlist.WatchlistScreen
import com.prabhat.stockup.ui.watchlist.WatchlistViewModel
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    // Manual dependency injection. The whole object graph is three constructors, so it is
    // wired by hand here. It is built once per ViewModel, so it survives rotation.
    private val viewModel: WatchlistViewModel by viewModels {
        viewModelFactory {
            initializer {
                val client = OkHttpClient.Builder()
                    // Without pings a silently dead network would never fail the socket.
                    .pingInterval(20, TimeUnit.SECONDS)
                    .build()
                WatchlistViewModel(StreamingPriceRepository(BinanceTickSource(client)))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is dark whatever the system theme is, so the bar icons are always light.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            StockUpTheme {
                WatchlistScreen(viewModel)
            }
        }
    }
}
