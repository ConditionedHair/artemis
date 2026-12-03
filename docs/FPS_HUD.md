# FPS HUD

Artemis's Minecraft 1.8.9 FPS HUD now supports the feature set of [EvergreenHUD's oneconfig FpsHud](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/FpsHud.kt), including its shared number-format options. This is an Artemis-native implementation, with no OneConfig or Compose dependency. The behaviour reference also includes Evergreen's `FrameTimeHelper`, `GenericNumberHud` and `ValueGradient` utilities.

## Settings

- **Format String** defaults to `#fps`. Tokens can be repeated and combined with literal text. Unknown tokens are left unchanged.
- `#fps`: vanilla debug FPS, unless the existing legacy smoothing option is enabled.
- `#avg`: average FPS from frame times.
- `#med` / `#p50`: median FPS.
- `#p95` / `#p99`: FPS equivalents of the 95th/99th percentile frame durations, not percentiles of instantaneous FPS.
- `#low1` / `#low01`: FPS equivalents of the average slowest 1%/0.1% of frames.
- `#cst`: Evergreen's consistency percentage.
- **Accuracy**: 0–8 decimal places, default 0. **Trailing Zeros** defaults on.
- **Update Rate**: 0–5 seconds, default 1. Zero updates each rendered frame. The Artemis slider allows continuous values rather than only half-second steps.
- **Color By Value**: off by default. Values transition through Evergreen's dark-green, light-green, yellow and red stops. Usual FPS is green, half usual FPS is red. Configured value opacity still applies, while value chroma is overridden. Tag/background colours remain independent.
- **Minimum/Maximum Quality**: inclusive 0–100% range, default full range. The endpoints are sorted if crossed. Artemis exposes two sliders rather than a dual-thumb slider.
- **Hide Above FPS**: integer 0–100000, default 0 (disabled). The threshold is strict: exactly the limit remains visible. This threshold and the quality range both apply.
- Existing prefix/suffix modes remain, with a new **Value only** mode for self-contained custom formats. For example, select Value only and enter `#fps FPS | 1% #low1`.

Existing enabled state, position, scale, colours, modes and smoothing are not reset. Missing settings are filled by the normal settings loader. The legacy smoothing option remains opt-in and affects the displayed counter and its quality/visibility evaluation, not measured frame-time statistics.

## Sampling and presentation

`FrameStatistics` records one monotonic-clock duration per existing `RenderGuiEvent`, emitted at the end of Minecraft's camera/render method. It does not sample at the 20 Hz tick rate. Sampling continues while the FPS HUD is hidden or disabled, so a low-quality-only visibility filter can recover and enabling the HUD has history available.

The ordinary statistics use frame durations completed within the last second, recalculated at most every 100 ms. Lows use completions within the last ten seconds, calculated at most once per second only when an enabled FPS HUD requests a `#low` token. Early results use the available history. Average and percentile FPS are reciprocal frame durations. Consistency matches Evergreen's unusual formula: `100 * (1 - (maxFrame - minFrame) / frameCount / sumFrameTimes)`.

The usual-FPS baseline starts with the first valid average and follows it with an exponential coefficient of 0.004 per statistics update. Until a baseline exists, quality filtering is bypassed and the configured colour is used. Text, visibility and value colour update together at the configured display cadence. Changing a formatting/visibility/value-colour setting bypasses that timer on the next render event.

Two upstream quirks are deliberately corrected: percentiles interpolate at `(count - 1) * percentile` so even/odd sample medians are correct, and windows expire by frame-completion timestamp rather than accumulated durations so long hitches remain in history for the full interval after completion.

`FrameRatePresentation` and `FrameRateCache` are pure, game-independent policies. `FrameRateHud` handles native-counter access, settings and Artemis's existing HUD elements. The width expands to fit formatted text, retaining the old 60-by-15 minimum/background styling. Position-editor preview uses representative 141 FPS / 144 baseline statistics and ignores visibility filters, without modifying live samples.

Text and integer settings use retained `TextField` controls and commit valid input immediately. Invalid intermediate integer input does not enter the configuration, and leaving the field restores its committed value. Their legacy settings bridge is read-only.

## Validation

- 16 new tests cover all tokens and aliases, decimal formatting, cold sampling, stable/uneven sampling, interpolated percentiles, low-percentile averages/history expiry and hitch retention, display cadence, live settings changes, thresholds, gradient/opacity, retained text/integer settings, existing-config preservation, save/reload and isolated construction from the shaded/remapped JAR.
- The complete suite passes **165 JUnit tests**, agent smoke and Kotlin formatting on the default JDK and with Java 8 test/smoke runtimes.
- Native in-game interaction and visual validation of this FPS change have not been performed. Existing offline latency and intermittent bootstrap issues are outside this change.
