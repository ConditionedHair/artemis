# Ping HUD

Behaviour follows the [EvergreenHUD PingHud 1.8.9 variant](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/PingHud.kt), implemented with Artemis settings and Minecraft's own status protocol classes, without OneConfig dependencies.

- Measures a separate server-status ping/pong round trip, not the player-list latency. DNS, SRV lookup and connection setup run on a daemon worker and are excluded from the displayed RTT.
- Refresh defaults to 1000 ms, adjustable from 1000 to 5000 ms. The delay starts after completion or failure. Only one request per HUD can be active, with a five-second deadline.
- Format defaults to `#pingms`. `#ping`, `#avg` and `#high` expand to current, integer-truncated average and highest successful measurements. For example: `#pingms (avg #avg / high #high)`.
- Statistics reset on disconnect, server-address change or a new play connection, including reconnecting to the same address. Failed requests retain the last successful value and do not add samples.
- Single player displays 0 ms and can be hidden. Unknown values and editor previews display -1. No status connection is opened for single player or editor previews.
- Optional value colouring interpolates dark green, bright green, yellow and red from 30 ms or less to 200 ms or more, retaining configured opacity. Otherwise the normal Ping colour/chroma applies.
- Disabling the HUD cancels its active request. Late responses and connections cannot overwrite a new session. A server that blocks status requests remains unknown until a request succeeds, with no tab-list fallback.

The existing `PingDisplay` ID, position, scale, background and Ping colour settings remain. The old two-mode label setting is replaced by the format string, so set `Ping: #ping` or `#ping ms` to reproduce the earlier labels.

## Verification

JUnit tests cover cadence, exactly-once successful sampling, formatting, session resets, timeout/late results, disabling, disconnect, single-player suppression, interval bounds, colour endpoints and text padding. Java 8 local-server probes also exercise the real Minecraft/Netty transport in both named development classes and the remapped shipped JAR, checking protocol 47 status handshake, timed pong, cancellation and disconnect cleanup. Evidence is in `.cache/latency-hud/`.

No full Minecraft UI or remote-server session was run for this change. Status-ping RTT measures the separate status connection and need not equal gameplay latency.
