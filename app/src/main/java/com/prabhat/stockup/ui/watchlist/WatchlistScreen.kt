package com.prabhat.stockup.ui.watchlist

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prabhat.stockup.R
import com.prabhat.stockup.domain.ConnectionStatus
import com.prabhat.stockup.ui.theme.StockUpTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

private const val FLASH_ALPHA = 0.16f
private const val FLASH_FADE_MILLIS = 600

// Three columns on one line cannot grow without limit: at 2x text there is no room left for
// the ticker. The table follows the system text size up to this; the title follows it fully.
private const val MAX_TABLE_FONT_SCALE = 1.3f

private val ScreenPadding = 16.dp
private val ColumnGap = 12.dp
private val RowHeight = 68.dp
private val PillWidth = 74.dp
private val PillShape = RoundedCornerShape(6.dp)

// Built once, not on every recomposition.
private val TitleStyle = TextStyle(
    fontSize = 24.sp,
    lineHeight = 30.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.3).sp,
)
private val StatusStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
private val ColumnLabelStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
private val MonogramStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)
private val TickerStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
private val QuoteStyle = TextStyle(fontSize = 12.sp)
private val NameStyle = TextStyle(fontSize = 12.sp)

// Tabular digits keep a number the same width while its digits change.
private val PriceStyle = TextStyle(
    fontSize = 16.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
)
private val ChangeStyle = TextStyle(
    fontSize = 13.sp,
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
    val density = LocalDensity.current
    val tableDensity = remember(density) {
        Density(density.density, density.fontScale.coerceAtMost(MAX_TABLE_FONT_SCALE))
    }

    // safeDrawing also keeps the list clear of a display cut-out in landscape.
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Header(status)
            CompositionLocalProvider(LocalDensity provides tableDensity) {
                ColumnLabels()
                PriceList(rows = { state().rows }, stale = status != ConnectionStatus.LIVE)
            }
        }
    }
}

@Composable
private fun Header(status: ConnectionStatus) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding, end = ScreenPadding, top = 10.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.watchlist_title),
            style = TitleStyle,
            modifier = Modifier.weight(1f),
        )
        ConnectionBadge(status)
    }
}

@Composable
private fun ConnectionBadge(status: ConnectionStatus) {
    val (label, color) = when (status) {
        ConnectionStatus.LIVE -> R.string.status_live to MaterialTheme.colorScheme.primary
        ConnectionStatus.CONNECTING ->
            R.string.status_connecting to MaterialTheme.colorScheme.tertiary
        ConnectionStatus.RECONNECTING ->
            R.string.status_reconnecting to MaterialTheme.colorScheme.tertiary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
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
            .height(30.dp)
            .bottomHairline(MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.column_pair),
            style = ColumnLabelStyle,
            color = labelColor,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.column_last_price),
            style = ColumnLabelStyle,
            color = labelColor,
        )
        Text(
            text = stringResource(R.string.column_change),
            style = ColumnLabelStyle,
            color = labelColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = PillWidth),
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

/**
 * [stale] greys the price and the 24h pill and hides the arrow while the feed is not live.
 *
 * A tick recomposes this function and the price text. The pill is redone only when its text
 * changed and the arrow only when the direction flipped. [PairCell] takes two strings that
 * never change, so it is skipped every time.
 */
@Composable
private fun PriceRow(row: PriceRowUi, stale: Boolean) {
    val colors = MaterialTheme.colorScheme
    val tickColor = when (row.direction) {
        PriceDirection.UP -> colors.primary
        PriceDirection.DOWN -> colors.error
        PriceDirection.UNCHANGED -> Color.Transparent
    }
    val restColor = if (stale) colors.onSurfaceVariant else colors.onSurface
    val flash = remember { Animatable(0f) } // 1 right after a tick, fading to 0
    val latestRow by rememberUpdatedState(row)

    LaunchedEffect(flash) {
        // Watches the price alone: the 24h change can move while the price stands still,
        // and that must not flash.
        snapshotFlow { latestRow.price }
            .drop(1) // the value a row enters composition with is not a price change
            .collectLatest { // a newer price restarts the flash
                if (latestRow.direction == PriceDirection.UNCHANGED) return@collectLatest
                flash.snapTo(1f)
                flash.animateTo(0f, tween(FLASH_FADE_MILLIS))
            }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight) // a minimum, so large system text is not clipped
            .semantics(mergeDescendants = true) {} // a screen reader reads the row as one item
            // flash.value is read in the draw phase here and in the price colour below, so
            // each animation frame only redraws. Nothing is recomposed or measured again.
            .drawBehind { drawRect(tickColor, alpha = flash.value * FLASH_ALPHA) }
            .bottomHairline(colors.outlineVariant)
            .padding(horizontal = ScreenPadding, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PairCell(ticker = row.ticker, name = row.name, modifier = Modifier.weight(1f))
        DirectionArrow(if (stale) PriceDirection.UNCHANGED else row.direction)
        BasicText(
            text = row.priceText,
            style = PriceStyle,
            maxLines = 1,
            // The price takes the tick colour and fades back with the row tint.
            color = {
                val progress = flash.value
                if (progress == 0f) restColor else lerp(restColor, tickColor, progress)
            },
        )
        ChangePill(text = row.changeText, up = row.changePercent?.let { it >= 0 }, stale = stale)
    }
}

@Composable
private fun PairCell(ticker: String, name: String, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                .clearAndSetSemantics {}, // decoration: the ticker is read out next to it
            contentAlignment = Alignment.Center,
        ) {
            Text(text = ticker.take(1), style = MonogramStyle, color = muted)
        }
        Column {
            Row {
                Text(
                    text = ticker,
                    style = TickerStyle,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = stringResource(R.string.quote_suffix),
                    style = QuoteStyle,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = name,
                style = NameStyle,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Which way the last tick went, by shape as well as colour. Unlike the flash it stays, so the
 * direction can still be read after the tint has faded.
 *
 * A flip turns the triangle over and blends its colour. Both animated values are read in the
 * layer and draw blocks, so the animation redraws this one node and recomposes nothing.
 * The space is kept while there is no direction, so the price does not shift when one appears.
 */
@Composable
private fun DirectionArrow(direction: PriceDirection) {
    val up = direction == PriceDirection.UP
    val description = when (direction) {
        PriceDirection.UP -> stringResource(R.string.price_up)
        PriceDirection.DOWN -> stringResource(R.string.price_down)
        PriceDirection.UNCHANGED -> null
    }
    val rotation by animateFloatAsState(if (up) 0f else 180f, label = "arrowRotation")
    val alpha by animateFloatAsState(if (description == null) 0f else 1f, label = "arrowAlpha")
    val color by animateColorAsState(
        if (up) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        label = "arrowColor",
    )
    Spacer(
        Modifier
            .size(width = 10.dp, height = 8.dp)
            .then(
                if (description == null) Modifier
                else Modifier.semantics { contentDescription = description },
            )
            .graphicsLayer {
                rotationZ = rotation
                this.alpha = alpha
            }
            .drawWithCache {
                val triangle = Path().apply {
                    moveTo(size.width / 2, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                onDrawBehind { drawPath(triangle, color) }
            },
    )
}

/** The sign in [text] carries the direction as well as the colour. [up] is null before data. */
@Composable
private fun ChangePill(text: String, up: Boolean?, stale: Boolean) {
    val colors = MaterialTheme.colorScheme
    val (background, content) = when {
        stale || up == null -> colors.surfaceVariant to colors.onSurfaceVariant
        up -> colors.primaryContainer to colors.onPrimaryContainer
        else -> colors.errorContainer to colors.onErrorContainer
    }
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = PillWidth, minHeight = 30.dp)
            .background(background, PillShape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = ChangeStyle, color = content)
    }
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
        PriceRowUi(
            "BTCUSDT", "BTC", "Bitcoin", 48_682.04, "48,682.04", PriceDirection.UP, 1.69, "+1.69%",
        ),
        PriceRowUi(
            "ETHUSDT", "ETH", "Ethereum", 1_447.73, "1,447.73", PriceDirection.DOWN, -1.05, "−1.05%",
        ),
        PriceRowUi("ADAUSDT", "ADA", "Cardano", 0.1288, "0.12880"),
        PriceRowUi("AVAXUSDT", "AVAX", "Avalanche"),
    ),
)

@Preview(name = "Live, light")
@Preview(name = "Live, dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WatchlistLivePreview() {
    StockUpTheme { WatchlistContent(state = { previewState }) }
}

@Preview(name = "Reconnecting")
@Composable
private fun WatchlistReconnectingPreview() {
    val state = previewState.copy(status = ConnectionStatus.RECONNECTING)
    StockUpTheme { WatchlistContent(state = { state }) }
}
