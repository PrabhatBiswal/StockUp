package com.prabhat.stockup.ui.watchlist

import androidx.compose.animation.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabhat.stockup.R
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.ui.theme.StockUpTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

private val UpColor = Color(0xFF1FA35C)
private val DownColor = Color(0xFFE5484D)
private val PendingColor = Color(0xFFF5A524)

private const val FLASH_ALPHA = 0.35f
private const val FLASH_FADE_MILLIS = 600

@Composable
fun WatchlistScreen(viewModel: WatchlistViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WatchlistContent(state = { state })
}

/**
 * Takes the state as a lambda so it is read only inside the two slots that use it. A price
 * update then re-runs those slots, not the Scaffold or the top bar around them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchlistContent(state: () -> WatchlistUiState) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.watchlist_title)) },
                actions = { ConnectionBadge(state().status) },
            )
        },
    ) { innerPadding ->
        PriceList(rows = state().rows, contentPadding = innerPadding)
    }
}

@Composable
private fun PriceList(rows: List<PriceRowUi>, contentPadding: PaddingValues) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        // A stable key ties each row's flash animation to its symbol, not its position.
        items(items = rows, key = { it.symbol }) { row ->
            PriceRow(row)
            HorizontalDivider()
        }
    }
}

@Composable
private fun PriceRow(row: PriceRowUi) {
    val flash = remember { Animatable(Color.Transparent) }
    val latestRow by rememberUpdatedState(row)

    LaunchedEffect(flash) {
        snapshotFlow { latestRow }
            .drop(1) // the value a row enters composition with is not a price change
            .collectLatest { changed -> // a newer price restarts the flash
                val color = changed.direction.color ?: return@collectLatest
                flash.snapTo(color.copy(alpha = FLASH_ALPHA))
                flash.animateTo(color.copy(alpha = 0f), tween(FLASH_FADE_MILLIS))
            }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // flash.value is read in the draw phase, so each animation frame only redraws
            // this row's background. Nothing is recomposed or measured again.
            .drawBehind { drawRect(flash.value) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.ticker, style = MaterialTheme.typography.titleMedium)
            Text(
                text = row.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val directionColor = row.direction.color ?: MaterialTheme.colorScheme.onSurface
        Text(
            text = row.priceText,
            color = directionColor,
            // Tabular digits keep the price the same width as its digits change.
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        )
        // The arrow carries the direction for anyone who cannot tell the two colours apart.
        Text(
            text = row.direction.arrow,
            color = directionColor,
            textAlign = TextAlign.End,
            modifier = Modifier.width(24.dp),
        )
    }
}

@Composable
private fun ConnectionBadge(status: ConnectionStatus) {
    val (label, color) = when (status) {
        ConnectionStatus.CONNECTING -> R.string.status_connecting to PendingColor
        ConnectionStatus.LIVE -> R.string.status_live to UpColor
        ConnectionStatus.RECONNECTING -> R.string.status_reconnecting to DownColor
    }
    Row(
        modifier = Modifier.padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text = stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

private val PriceDirection.color: Color?
    get() = when (this) {
        PriceDirection.UP -> UpColor
        PriceDirection.DOWN -> DownColor
        PriceDirection.UNCHANGED -> null
    }

private val PriceDirection.arrow: String
    get() = when (this) {
        PriceDirection.UP -> "▲"
        PriceDirection.DOWN -> "▼"
        PriceDirection.UNCHANGED -> ""
    }

@Preview(showBackground = true)
@Composable
private fun WatchlistPreview() {
    val state = WatchlistUiState(
        status = ConnectionStatus.LIVE,
        rows = listOf(
            PriceRowUi("BTCUSDT", "BTC", "Bitcoin", 48_483.0, "48,483.00", PriceDirection.UP),
            PriceRowUi("ETHUSDT", "ETH", "Ethereum", 1_440.02, "1,440.02", PriceDirection.DOWN),
            PriceRowUi("DOGEUSDT", "DOGE", "Dogecoin"),
        ),
    )
    StockUpTheme { WatchlistContent(state = { state }) }
}
