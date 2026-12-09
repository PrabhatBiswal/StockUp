# StockUp: live watchlist

A single-screen Android app that streams live prices for 8 instruments and flashes each row
green or red as its price moves. Built with Kotlin, Jetpack Compose (Material 3), Coroutines
and Flow.

The feed is Binance's public WebSocket (`aggTrade` for BTC, ETH, SOL, BNB, XRP, ADA, DOGE and
AVAX against USDT). It needs no API key and trades around the clock.

## Run it

Requirements: Android Studio with AGP 9.5 support, Android SDK platform 37, a device or
emulator on API 24 or newer with internet access.

- **Android Studio:** open the folder, let Gradle sync, run the `app` configuration.
- **Command line:**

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

MVVM in one Gradle module, split into three packages. `domain` is plain Kotlin with no
Android imports; `data` and `ui` both depend on it and not on each other.

```
 Binance WebSocket            tens of trades per second, in bursts
        │
        ▼
 BinanceTickSource            data     one OkHttp socket wrapped in callbackFlow
        │  Flow<FeedEvent>
        ▼
 StreamingPriceRepository     data     fold trades into Map<symbol, price>
        │                              publish at most one snapshot per 150 ms
        │                              reconnect with exponential backoff
        │  Flow<MarketSnapshot>        (runs on Dispatchers.Default)
        ▼
 PriceRepository              domain   the interface the ViewModel depends on
        │
        ▼
 WatchlistViewModel           ui       compare with previous price → UP / DOWN
        │                              stateIn(WhileSubscribed(5 s))
        │  StateFlow<WatchlistUiState>
        ▼
 WatchlistScreen              ui       collectAsStateWithLifecycle
                                       LazyColumn(key = symbol), flash drawn in drawBehind
```

Choices worth explaining:

- **The data layer throttles, not the UI.** Every trade updates a per-symbol map, but only the
  latest map is emitted, at most once per 150 ms. In a 35-second run against the real feed,
  690 trades became 145 snapshots. The UI never sees a rate it cannot draw.
- **`TickSource` is one connection and nothing else.** Its flow ends when the socket drops.
  Reconnection and backoff (1 s doubling to 30 s) live in the repository, where a fake source
  and virtual time can test them.
- **Direction is state, computed in the ViewModel.** Composables receive a formatted price and
  an `UP`/`DOWN`/`UNCHANGED` enum. They do no comparing or formatting.
- **The socket follows the screen.** `collectAsStateWithLifecycle` stops collecting when the
  app goes to the background, and `WhileSubscribed(5_000)` closes the socket 5 seconds later.
  A rotation is shorter than that, so it does not reconnect.
- **Manual dependency injection.** The object graph is three constructors, wired in
  `MainActivity` through a ViewModel factory.

## How recomposition is kept low

1. **Fewer updates.** At most about 7 state emissions per second, whatever the trade rate.
2. **Unchanged rows are skipped.** `PriceRowUi` is an immutable data class of stable types. The
   ViewModel reuses the same instance for any row whose price did not move, and the list is
   keyed by symbol, so a BTC tick recomposes the BTC row only.
3. **The flash does not recompose.** Each row owns an `Animatable<Color>` that snaps to green
   or red and fades to transparent. Its value is read inside `drawBehind`, so every animation
   frame is a redraw of one row's background, with no recomposition and no layout.
4. **State is read where it is used.** `WatchlistContent` takes the state as a lambda and
   reads it inside the top bar's action slot and the list slot. A price update re-runs those
   two slots and leaves the `Scaffold` and the title alone.
5. **No layout jitter.** Prices use tabular digits, so a changing digit does not change the
   text width.

### Verifying it

**Layout Inspector.** Run the app on a device, open Layout Inspector in Android Studio and
turn on *Show Recomposition Counts*. What to look for:

- a `PriceRow`'s recomposition count rises only when that symbol's price changes; the other
  rows gain skips instead;
- no counts move while a flash is fading;
- the `TopAppBar` title stays at zero, and `ConnectionBadge` recomposes only when the
  connection status changes.

**Compiler report, no device needed.**

```bash
./gradlew :app:compileDebugKotlin -PcomposeReports --rerun-tasks
```

writes `app/build/compose_reports/app-composables.txt`. Every composable in the app is listed
as `restartable skippable`, and `app-classes.txt` lists `PriceRowUi` as stable.

**Measured on a phone.** Release build on a 60 Hz Android 16 device, 30 seconds of live
updates, read with `adb shell dumpsys gfxinfo com.prabhat.stockup`: 1,411 frames, median
11 ms, 95th percentile 17 ms, 99th percentile 24 ms. 32 frames (2.3%) missed the 16.6 ms
deadline and the slowest took 32 ms. The debug build is slower (5.3% late frames), as debug
Compose builds are.

## Tests

`./gradlew test` runs 9 JVM tests. They drive the real repository and ViewModel with a
`FakeTickSource` on virtual time:

- a burst of 100 trades becomes one snapshot holding the latest price per symbol;
- a quiet feed emits nothing;
- a dropped connection keeps the prices, reports `RECONNECTING`, then recovers;
- backoff doubles while the feed keeps failing;
- direction is derived from consecutive throttled prices, and a row whose price did not
  move keeps its instance;
- a captured Binance frame parses, and frames that are not trades are ignored.

## Trade-offs

- **Crypto pairs stand in for stocks.** Free stock feeds need an API key and go quiet outside
  market hours. A reviewer can run this at any time with no setup, and the engineering problem
  (a bursty feed driving a list) is the same.
- **150 ms throttle.** Fast enough to feel live, slow enough that each flash is readable.
  Trades inside a window are dropped on purpose, so the direction shown is the net move
  across the window. `Flow.sample` is still marked `@FlowPreview`.
- **Manual DI instead of Hilt.** No annotation processing and nothing hidden, at the cost of
  wiring by hand. It stops being the cheaper option once there are several screens.
- **One module.** Layer boundaries are packages, enforced by convention rather than by the
  compiler. There are no use-case classes because they would only forward to the repository.
- **Prices are `Double`.** They are displayed and compared, never added up. Arithmetic on
  money would call for `BigDecimal`.
- **A new 8-entry map per trade.** Immutable snapshots keep the pipeline free of shared
  mutable state. With hundreds of symbols a persistent map would be the better choice.
- **Reconnection is simple.** Backoff has no jitter and does not listen for connectivity
  changes. After a reconnect a price stays stale until that symbol's next trade.
- **Versions.** Libraries are current stable releases, except the Compose BOM (2026.09.00):
  newer ones require compile SDK 37.1. `targetSdk` is 35 and `compileSdk` is 37.

## Deliberately left out

Adding and removing symbols, search, sparklines, persistence, a REST snapshot for prices
before the first trade, multiple screens and theming options. None is needed to show the
streaming and rendering work, and each would add code that distracts from it.
