package com.prabhat.stockup.ui.watchlist

import android.content.res.Configuration
import androidx.compose.animation.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabhat.stockup.R
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.ui.theme.StockUpTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

private const val FLASH_ALPHA = 0.22f
private const val FLASH_FADE_MILLIS = 600

private val ScreenPadding = 20.dp
private val RowHeight = 64.dp

// Built once, not on every recomposition.
private val TitleStyle = TextStyle(
    fontSize = 30.sp,
    lineHeight = 36.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.5).sp,
)
private val SubtitleStyle = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
private val StatusStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
private val ColumnLabelStyle = TextStyle(
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.9.sp,
)
private val TickerStyle = TextStyle(
    fontSize = 16.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.2.sp,
)
private val NameStyle = TextStyle(fontSize = 13.sp)

// Tabular digits keep a price the same width while its digits change.
private val PriceStyle = TextStyle(
    fontSize = 17.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
)

@Composable
fun WatchlistScreen(viewModel: WatchlistViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WatchlistContent(state = { state })
}

/**
 * Takes the state as a lambda so that nothing here reads it during composition.
 *
 * Prices change several times a second; the connection status almost never does.
 * [derivedStateOf] lets the header and the stale styling observe the status alone, and the
 * list reads the rows inside LazyColumn's own content block. A price update therefore reaches
 * the changed rows without recomposing this function, the header or the list wrapper.
 */
@Composable
private fun WatchlistContent(state: () -> WatchlistUiState) {
    val status by remember(state) { derivedStateOf { state().status } }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Header(status)
            ColumnLabels()
            PriceList(rows = { state().rows }, stale = status != ConnectionStatus.LIVE)
        }
    }
}

@Composable
private fun Header(status: ConnectionStatus) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding, end = ScreenPadding, top = 12.dp, bottom = 18.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.watchlist_title), style = TitleStyle)
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.watchlist_subtitle),
                style = SubtitleStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ConnectionBadge(status, modifier = Modifier.height(36.dp))
    }
}

@Composable
private fun ConnectionBadge(status: ConnectionStatus, modifier: Modifier = Modifier) {
    val (label, color) = when (status) {
        ConnectionStatus.LIVE -> R.string.status_live to MaterialTheme.colorScheme.primary
        ConnectionStatus.CONNECTING ->
            R.string.status_connecting to MaterialTheme.colorScheme.tertiary
        ConnectionStatus.RECONNECTING ->
            R.string.status_reconnecting to MaterialTheme.colorScheme.tertiary
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text = stringResource(label), style = StatusStyle)
    }
}

@Composable
private fun ColumnLabels() {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .bottomHairline(MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.column_pair).uppercase(),
            style = ColumnLabelStyle,
            color = labelColor,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.column_last_price).uppercase(),
            style = ColumnLabelStyle,
            color = labelColor,
        )
    }
}

@Composable
private fun PriceList(rows: () -> List<PriceRowUi>, stale: Boolean) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // rows() is read here, inside LazyColumn's content block, which LazyColumn observes
        // by itself. A new list updates the items without recomposing PriceList.
        // The key ties each row's flash animation to its symbol, not its position.
        items(items = rows(), key = { it.symbol }) { row ->
            PriceRow(row = row, stale = stale)
        }
    }
}

/** [stale] greys the price and hides the arrow while the feed is not live. */
@Composable
private fun PriceRow(row: PriceRowUi, stale: Boolean) {
    val upColor = MaterialTheme.colorScheme.primary
    val downColor = MaterialTheme.colorScheme.error
    val flash = remember { Animatable(Color.Transparent) }
    val latestRow by rememberUpdatedState(row)

    LaunchedEffect(flash) {
        snapshotFlow { latestRow }
            .drop(1) // the value a row enters composition with is not a price change
            .collectLatest { changed -> // a newer price restarts the flash
                val color = when (changed.direction) {
                    PriceDirection.UP -> upColor
                    PriceDirection.DOWN -> downColor
                    PriceDirection.UNCHANGED -> return@collectLatest
                }
                flash.snapTo(color.copy(alpha = FLASH_ALPHA))
                flash.animateTo(color.copy(alpha = 0f), tween(FLASH_FADE_MILLIS))
            }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            // flash.value is read in the draw phase, so each animation frame only redraws
            // this row's background. Nothing is recomposed or measured again.
            .drawBehind { drawRect(flash.value) }
            .bottomHairline(MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = row.ticker, style = TickerStyle)
            Spacer(Modifier.height(2.dp))
            Text(
                text = row.name,
                style = NameStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!stale) DirectionArrow(row.direction, upColor, downColor)
        Spacer(Modifier.width(8.dp))
        Text(
            text = row.priceText,
            style = PriceStyle,
            color = if (stale) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/** A triangle, so direction is carried by shape as well as by colour. */
@Composable
private fun DirectionArrow(direction: PriceDirection, upColor: Color, downColor: Color) {
    if (direction == PriceDirection.UNCHANGED) return
    val up = direction == PriceDirection.UP
    val description = stringResource(if (up) R.string.price_up else R.string.price_down)
    Spacer(
        Modifier
            .size(width = 10.dp, height = 8.dp)
            .semantics { contentDescription = description }
            .drawWithCache {
                val triangle = Path().apply {
                    if (up) {
                        moveTo(size.width / 2, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                    } else {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width / 2, size.height)
                    }
                    close()
                }
                onDrawBehind { drawPath(triangle, if (up) upColor else downColor) }
            },
    )
}

/** A 1 dp line drawn along the bottom edge, instead of a divider composable per row. */
private fun Modifier.bottomHairline(color: Color): Modifier = drawBehind {
    val thickness = 1.dp.toPx()
    val y = size.height - thickness / 2
    drawLine(color, Offset(0f, y), Offset(size.width, y), thickness)
}

private val previewState = WatchlistUiState(
    status = ConnectionStatus.LIVE,
    rows = listOf(
        PriceRowUi("BTCUSDT", "BTC", "Bitcoin", 48_601.52, "48,601.52", PriceDirection.UP),
        PriceRowUi("ETHUSDT", "ETH", "Ethereum", 1_450.28, "1,450.28", PriceDirection.DOWN),
        PriceRowUi("ADAUSDT", "ADA", "Cardano", 0.1289, "0.12890"),
        PriceRowUi("AVAXUSDT", "AVAX", "Avalanche"),
    ),
)

@Preview(name = "Live, light", showBackground = true)
@Preview(name = "Live, dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WatchlistLivePreview() {
    StockUpTheme { WatchlistContent(state = { previewState }) }
}

@Preview(name = "Reconnecting", showBackground = true)
@Composable
private fun WatchlistReconnectingPreview() {
    val state = previewState.copy(status = ConnectionStatus.RECONNECTING)
    StockUpTheme { WatchlistContent(state = { state }) }
}
