# StockUp: live watchlist

A single-screen Android app that streams live prices for 8 instruments. Each row shows the
24-hour change, flashes green or red when the price moves, and has an arrow that turns to the
new direction. It is written in Kotlin with Jetpack Compose (Material 3), Coroutines and Flow.

<p>
  <img src="docs/watchlist-light.png" alt="Watchlist in the light theme: an arrow beside each price, soft 24h change pills, and the SOL and BNB rows flashing green" width="260">
  <img src="docs/watchlist-dark.png" alt="Watchlist in the dark theme, the BTC and BNB rows flashing green" width="260">
  <img src="docs/watchlist-reconnecting.png" alt="Watchlist while reconnecting, with prices and pills greyed out and the arrows hidden" width="260">
</p>

The feed is Binance's public WebSocket for BTC, ETH, SOL, BNB, XRP, ADA, DOGE and AVAX against
USDT. The live price comes from `aggTrade` and the 24-hour open from `miniTicker`. The feed
needs no API key and trades around the clock.

## Run it

You need Android Studio with AGP 9.5 support, Android SDK platform 37, and a device or
emulator on API 24 or newer with internet access.

In Android Studio, open the folder, let Gradle sync and run the `app` configuration. From the
command line:

```bash
./gradlew installDebug   # build and install on the connected device
./gradlew test           # JVM unit tests
```

The Gradle daemon runs on JDK 25 (`gradle/gradle-daemon-jvm.properties`). Android Studio's
bundled JDK satisfies that. From a plain terminal, Gradle downloads a matching JDK on first
run if it does not find one.

If `stream.binance.com` is blocked on your network, change `BASE_URL` in
`BinanceTickSource.kt` to `wss://data-stream.binance.vision/stream`.

## Architecture

MVVM in one Gradle module with three packages. `domain` is plain Kotlin with no Android
imports. `data` and `ui` both depend on it and not on each other.

```
 Binance WebSocket            tens of trades per second, in bursts
        │
        ▼
 BinanceTickSource            data     one OkHttp socket wrapped in callbackFlow
        │  Flow<FeedEvent>
        ▼
 StreamingPriceRepository     data     fold events into price and 24h-open maps
        │                              publish at most one snapshot per 150 ms
        │                              reconnect with exponential backoff
        │  Flow<MarketSnapshot>        (runs on Dispatchers.Default)
        ▼
 PriceRepository              domain   the interface the ViewModel depends on
        │
        ▼
 WatchlistViewModel           ui       compare with previous price → UP / DOWN
        │                              price against 24h open → change in percent
        │                              stateIn(WhileSubscribed(5 s))
        │  StateFlow<WatchlistUiState>
        ▼
 WatchlistScreen              ui       collectAsStateWithLifecycle
                                       LazyColumn(key = symbol), flash drawn in drawBehind
```

Why it is built this way:

- Throttling happens in the data layer. Every trade updates a per-symbol map, but only the
  latest map is emitted, at most once per 150 ms. In a 35-second run against the real feed,
  690 trades became 145 snapshots.
- `TickSource` is a single connection, and its flow ends when the socket drops. Reconnection
  and backoff (1 s doubling to 30 s) are in the repository, where I can test them with a fake
  source and virtual time.
- Direction and 24h change are computed in the ViewModel and kept in the state. Composables
  receive a formatted price, an `UP`/`DOWN`/`UNCHANGED` enum and a formatted percentage, and
  do no comparing or formatting themselves.
- The 24h change is worked out from the live price. Binance's ticker only updates about once
  a second, so the app takes just the 24h open from it and compares that with the latest
  trade. That way the percentage always agrees with the price next to it.
- The socket is open only while the screen is in use. `collectAsStateWithLifecycle` stops
  collecting when the app goes to the background, and `WhileSubscribed(5_000)` closes the
  socket 5 seconds later. A rotation is shorter than that, so it does not reconnect.
- Dependencies are wired by hand. The object graph is three constructors, set up in
  `MainActivity` through a ViewModel factory.

## Keeping recomposition low

1. The state updates less often: at most about 7 emissions per second, whatever the trade
   rate.
2. Unchanged rows are skipped. `PriceRowUi` is an immutable data class of stable types. The
   ViewModel reuses the same instance for any row that would look the same, and the list is
   keyed by symbol, so a BTC tick recomposes the BTC row only.
3. The flash does not recompose. Each row owns an `Animatable<Float>` that snaps to 1 on a
   tick and fades to 0. It is read in two places, both in the draw phase: `drawBehind` for the
   row tint, and the price text's `ColorProducer` for its colour. An animation frame redraws
   one row, with no recomposition and no layout.
4. State is read where it is used. `WatchlistContent` takes the state as a lambda and never
   reads it during its own composition. The connection status goes through `derivedStateOf`,
   so the header only observes the status. The rows are read inside `LazyColumn`'s content
   block, which `LazyColumn` observes by itself, so a price update reaches the changed rows
   without recomposing the screen, the header or the list wrapper.
5. A row is split by how often its parts change. The monogram and names (`PairCell`) take two
   strings that never change, so they are skipped on every tick. The 24h pill (`ChangePill`)
   is skipped unless its text changed, and the arrow (`DirectionArrow`) unless the direction
   flipped. Only the price text is redone each time.
6. The arrow animates the same way as the flash. On a flip it turns over and blends from one
   colour to the other. Both values are read in its layer and draw blocks, so the animation
   redraws one small node.
7. There is less to compose and draw. Row dividers are drawn on the row itself, so there is
   no divider composable per row, and the arrow is one `Spacer` with a draw modifier. Text
   styles are built once. Numbers use tabular digits, so a changing digit does not change the
   text width.

### Verifying it

I counted recompositions with a temporary `SideEffect` log in each composable. 30 seconds on
a phone gave:

| Composable | Recompositions | Why |
|---|---|---|
| `PriceRow`, all 8 rows together | 213 | 213 row changes: 170 price changes, plus 43 where only the 24h percentage moved |
| `ChangePill` | 137 | the displayed percentage changed 137 times |
| `DirectionArrow` | 86 | the direction flipped 86 times |
| `PairCell` | 0 | its inputs never change |
| `WatchlistContent`, `Header`, `ConnectionBadge`, `ColumnLabels`, `PriceList` | 0 | 162 snapshots arrived, none of them reached these |

To see the same thing live, run the app, open Layout Inspector in Android Studio and turn on
*Show Recomposition Counts*. A `PriceRow`'s count rises only when that symbol's price or
percentage changes, and `PairCell` shows skips instead of recompositions. No counts move while
a flash is fading, and the header stays at zero until the connection status changes.

The compiler report can be checked without a device:

```bash
./gradlew :app:compileDebugKotlin -PcomposeReports --rerun-tasks
```

This writes `app/build/compose_reports/app-composables.txt`. Every composable in the app is
listed as `restartable skippable`, and `app-classes.txt` lists `PriceRowUi` as stable.

Frame timing is from a release build on an Android 16 phone over 30 seconds of live updates,
read with `adb shell dumpsys gfxinfo com.prabhat.stockup`. The display was running at 60 Hz,
so the budget is 16.7 ms a frame:

| Install state | Frames | Late frames | Median | 95th | 99th |
|---|---|---|---|---|---|
| Compiled with the bundled baseline profiles, as after a store install | 1,691 | 4 (0.24%) | 13 ms | 16 ms | 20 ms |
| Fresh `adb install`, code still being JIT-compiled | 1,720 | 7 (0.41%) | 12 ms | 18 ms | 24 ms |

Debug builds are slower again and are not a fair measure of Compose performance.

## Tests

`./gradlew test` runs 12 JVM tests. They drive the real repository and ViewModel with a
`FakeTickSource` on virtual time:

- a burst of 100 trades becomes one snapshot holding the latest price per symbol;
- a quiet feed emits nothing;
- a dropped connection keeps the prices, reports `RECONNECTING`, then recovers;
- backoff doubles while the feed keeps failing;
- direction is derived from consecutive throttled prices, and a row whose price did not
  move keeps its instance;
- the 24h change is the live price against the 24h open, does not count as a price move, and
  leaves the row alone when the shift is too small to show;
- captured Binance trade and mini-ticker frames parse, and other frames are ignored;
- prices that are not a positive finite number are dropped, including a 24h open of zero,
  which would otherwise be divided by.

## Trade-offs

- Crypto pairs instead of stocks. The brief says stocks. The watchlist shows crypto pairs on
  purpose.

  Why not stocks:
  - Free real-time stock feeds need an API key. A key cannot be committed to a public repo, so
    a reviewer would have to sign up for one before the app showed anything.
  - Stock markets are open for only a few hours a day. Outside those hours no trades arrive,
    so the list would sit frozen, with no arrows and no flashes, for most of the day.
  - The free streams carry trades only, so the 24h change would need a separate REST call per
    symbol.

  Why crypto:
  - Binance's WebSocket is public. It needs no key and no account, so the app runs straight
    after cloning.
  - It trades around the clock, so the animations are live whenever the app is opened.
  - The 24h open arrives on the same socket.

  The engineering problem (a bursty feed driving a list) is the same either way. The feed sits
  behind `TickSource`, so a stock feed would be a new `TickSource` and a different symbol list.
- The throttle is 150 ms. That is fast enough to feel live, and each flash can still be read.
  Trades inside a window are dropped on purpose, so the direction shown is the net move
  across the window. `Flow.sample` is still marked `@FlowPreview`.
- I wired dependencies by hand and did not use Hilt. There is no annotation processing and
  all the wiring is in one visible place, but with several screens it would stop being the
  cheaper option.
- There is one module, so the layer boundaries are packages and the compiler does not enforce
  them. I left out use-case classes because they would only forward to the repository.
- Prices are `Double`. They are displayed and compared but never added up. Arithmetic on
  money would call for `BigDecimal`.
- Every trade allocates a new 8-entry map. Immutable snapshots keep the pipeline free of
  shared mutable state. With hundreds of symbols a persistent map would be the better choice.
- Reconnection is simple. Backoff has no jitter and does not listen for connectivity changes.
  After a reconnect a price stays stale until that symbol's next trade.
- The palettes are fixed and the font is the system one. Light and dark follow the system
  setting. Dynamic colour is off so that green and red keep their meaning.
- Table text stops growing at 1.3x. Three columns on one line leave no room for the ticker at
  2x system text, so the table follows the system text size up to 1.3x. The title follows it
  fully. A two-line row layout would lift the limit.
- The 24h pill starts empty. It shows a dash until that symbol's first mini-ticker frame
  arrives. Binance only sends one when the ticker changed, so a quiet pair can wait several
  seconds.
- Libraries are current stable releases, except the Compose BOM (2026.09.00), because newer
  ones require compile SDK 37.1. `targetSdk` is 35 and `compileSdk` is 37.

## Left out

I left out adding and removing symbols, search, sparklines, persistence, a REST snapshot for
prices before the first trade, multiple screens and theming options. The brief is about
streaming and rendering, and none of these is needed to show that.
