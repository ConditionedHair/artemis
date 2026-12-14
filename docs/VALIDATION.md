# Verification and limitations

## Shared mod portability

All **18 built-in mod definitions** now live in core. The independent core build passes
**18 tests** without a Minecraft client JAR, LWJGL or a version project. Tests construct every
mod, verify the shared catalogue and descriptor-based compatibility, inspect compiled core
bytecode for native references, and exercise FOV/item/legacy/chat policy with recording render
adapters. `verifyCoreDependencies` also rejects game libraries on core's compile classpath.

The full build passes **481 tests** (18 core, 463 native/packaged) on both the default JVM
and Java 8, plus agent smoke and formatting. The core ownership test first failed because FOV was not available without the
version module. Core definitions no longer install native transformers; the client installs
platform rendering hooks after compatible registration and settings restoration. Existing
bytecode, settings, ID/order and packaged linkage regressions pass.

A Spec review caught the Reach hook remaining in the unconditional transformer set. Reach
and optional Nametag hooks now dispatch only for selected registered mods. Two packaged
eligibility regressions failed before that correction and passed afterwards. The Standards
review found no issues; native rendering correctness still requires an explicit in-game run.

Evidence: `.cache/mod-portability/{ownership-red,core-build,build-final,build-java8-final,eligibility-red,eligibility-green}.log` and worker-scoped
FOV/item/legacy/chat red/green and packaged-adapter logs in the same directory. No native
Minecraft/OpenGL session was run for this correction; actual support remains 1.8.9 only.

## Core / versions extraction

The multi-version extraction passes **459 JUnit tests**, with zero failures, errors or skips,
on Java 8, plus packaged `-javaagent` smoke startup and Kotlin formatting.
`./gradlew :core:build` also succeeds independently without game compilation tasks.
The 22 Python runtime-preparation tests pass. Evidence:
`.cache/multiversion/{core-build,build-final,build-java8-final,python-tests}.log`.

New contracts cover lazy version metadata, filtering factories before construction, selected
position/FPS/potion/latency/reach observations, portable input/movement policy and core's lack
of native imports. Existing official-bytecode, repeated transformation, packaged linkage,
settings and external Java mod regressions remain in the version integration suite.
The lazy metadata test failed against eager adapter construction before the fix.
A two-axis static review found no Standards issues and one Spec regression: copying movement
booleans at the end of each tick delayed toggle application. The new ordering test failed,
then passed after native movement was changed to consume a live shared `MovementPolicy`.
Evidence: `.cache/multiversion/movement-order-{red,green}.log`. Native input installation
and 1.8.9 potion atlas regions also have explicit packaged/adapter contracts.

No native Minecraft/OpenGL or multiplayer session was run for this restructure. Passing JVM
contracts does not establish visual parity, native input ordering or support for any second
Minecraft version. Only 1.8.9 is implemented. See [MULTIVERSION.md](MULTIVERSION.md).

## Automated verification

```sh
./gradlew clean build
python3 -m unittest discover -s tools -p 'test_prepare_client.py'
```

`build` includes JUnit behaviour and packaged-artifact tests, real `-javaagent`
smoke startup, and Kotlin formatting. Tests cover settings serialization,
rendering abstractions, external Java interoperability, hooks, game-member
linkage and JVM verification. They do not open Minecraft or exercise OpenGL.
The optional `-Pjava8Home=/path/to/java8` runs tests and smoke checks on Java 8
while Gradle still uses JDK 17+.

The independent [Nametags module](NAMETAGS.md) passes all **414 JUnit tests**
with Java 8, zero failures/errors/skips, agent smoke startup and Kotlin formatting.
Twelve new tests cover settings, presentation policy, official/named game bytecode,
idempotence, packaged JVM linkage, locally supplied OptiFine bytes, preserved
range gates, team visibility, invisibility, riders and exceptional inventory cleanup.
Full-build evidence: `.cache/nametags/{build-final,build-java8-final}.log`.

A fresh native Java 8 x86_64 OptiFine session reached the existing local world.
Inspected screenshots confirm the styled third-person self label, rounded purple
background, custom text/shadow, optional label in the creative inventory's player
tab, Hide All suppression and player-label visibility with F1. Evidence:
`.cache/nametags/screenshots/{third-person-styled,inventory-player-final,hide-all,f1-visible}.png`
and `.cache/nametags/launch.log`. Temporary attach agents scheduled game-thread
validation actions only. An early tab-selection probe ran after its screen had
closed and logged a probe-only NullPointerException; the corrected combined
open/select probe succeeded. No production nametag exception or native crash
was observed. Temporary module/camera/F1/focus settings were restored, the world
was saved/unloaded and the validation client exited. Multiplayer entity rendering,
all style combinations and exhaustive GL-state restoration remain unverified live.

The Resource Pack HUD adaptation passes all 402 JUnit tests with Java 8, agent
smoke startup and Kotlin formatting. Eleven new tests cover texture-pack ZIP/directory
inspection, missing/corrupt packs, description wrapping and Minecraft formatting,
card dimensions, preview isolation, tick refresh, fallback and the default icon's colour.
The colour regression fails against the grey unknown-pack asset and passes against
Minecraft's full-colour `/pack.png`. No native Minecraft or OpenGL session was run
for the icon fix. Evidence: `.cache/resource-pack-hud/icon-{red,build-final}.log`.
See [RESOURCE_PACK_HUD.md](RESOURCE_PACK_HUD.md).

The Coordinates HUD adaptation passes all 391 JUnit tests with Java 8, agent smoke
startup and Kotlin formatting. Ten new tests cover manually renamed profiles, dimension
conversion, exact facing signs, angles, field toggles, precision, measured layouts,
preview isolation, unavailable-player reset and label colours. No native Minecraft/UI
or OpenGL session was run. Evidence: `.cache/gps-hud/build-final.log`.
See [COORDINATES_HUD.md](COORDINATES_HUD.md).

The camelCase mod-setting migration passes all 381 JUnit tests with Java 8,
agent smoke startup and Kotlin formatting. Tests cover every built-in control's
setting references, old-key load/save round trips across all configurable built-ins,
canonical-key precedence, validation, unknown-key preservation, locale independence,
uppercase keystroke rows and preservation of versioned armour settings. A separate
runtime defaults comparison confirms all 252 entries retain their types and values
modulo key casing, including 179 renamed entries. No native game/UI session was run.
Evidence: `.cache/camel-case/{build-final.log,defaults-before.tsv,defaults-after.tsv}`.

The Ping HUD adaptation passes all 375 JUnit tests with Java 8, agent smoke startup
and Kotlin formatting. New tests cover request cadence, successful-sample statistics, server
resets, timeout/cancellation, single-player handling, formatting and value colours.
Local Java 8 probes against real Minecraft/Netty classes also pass for named code
and the remapped shipped JAR: protocol-47 status handshake, timed pong, cancellation
and disconnect cleanup. No full game/UI or remote-server session was run. Evidence:
`.cache/latency-hud/{build-final,probe,probe-production}.log`. See [LATENCY_HUD.md](LATENCY_HUD.md).

The permanent mouse-delay integration passed all 364 JUnit tests, real agent
smoke startup and Kotlin formatting with Java 8 test/smoke runtimes. Its regression
tests verify platform-owned registration without mod construction, absence of the
removed mod in the shipped agent, and execute the actual obfuscated 1.8.9
`Entity.getLook` / patched `EntityLivingBase.getLook` methods in a minimal JVM
hierarchy. Deliberately divergent head/camera yaw demonstrates vanilla's stale
local direction and the corrected camera direction at partial ticks 0, 0.5 and 1,
while other living entities retain head yaw. The vector factory records rotation
inputs instead of performing vector maths. This does not establish the cause of
any remaining perceived input latency. No native game/input session was run.
Evidence: `.cache/mouse-delay-fix/{test-red,test-green,build-final}.log`.

The Mouse Strokes addition passed all 360 JUnit tests, real agent smoke startup
and Kotlin formatting with Java 8 test/smoke runtimes. Coverage includes motion
clamping/decay, yaw wrapping, input continuity and history expiry, preview rendering
and bounds, the dedicated icon atlas, a worst-case trail geometry budget, raw
non-consuming input tracking, and real named/obfuscated MouseHelper hook bytecode.
Snake geometry uses one batched native render submission, at most 512 trail discs
plus head/centre markers, and skips fully transparent discs. No full Minecraft
launch or native OpenGL/input validation was performed for this addition.
Build evidence: `.cache/mouse-strokes/build-final.log`. See
[`MOUSE_STROKES_HUD.md`](MOUSE_STROKES_HUD.md) for controls and implementation.

The readable-mapping migration passed all 344 JUnit tests, real agent smoke startup
and Kotlin formatting with Java 8 test/smoke runtimes. Coverage includes bundled
SRG lookup without game classes, class/member/array descriptor resolution,
readable and legacy hook annotations, explicit custom and partial mappings in
both annotation resolution and gameplay injection,
external OptiFine overrides, real named/obfuscated splash and native-control
bytecode, and isolated packaged-agent transformation/JVM verification. The
mapping resource is built from the generated SRG and included in the shipped JAR,
so runtime lookup does not require the development cache. No full Minecraft
launch or interactive gameplay validation was repeated for this migration.
Build evidence: `.cache/readable-mappings/build-final.log`.

The typed event-system refactor passed all 176 JUnit tests, agent smoke startup
and Kotlin formatting on the default JDK and with Java 8 test/smoke runtimes.
Fourteen event tests cover exact-type dispatch, ordering, subscriptions, owner
removal, snapshot/reentrant/concurrent mutation, failure isolation, injected
entry-point delivery and transformer listener cleanup. Native Minecraft startup
and gameplay have not been revalidated for this refactor.

The keystrokes expansion passed all 195 JUnit tests, agent smoke startup and
Kotlin formatting on the default JDK, plus a Java 8 test/smoke rerun. Coverage
includes real-client bytecode hooks for gameplay/menu mouse and keyboard queues and jumping,
row controls and geometry, fade timing, CPS expiry/rebinding and isolated agent
construction. Native Minecraft input/rendering has not been revalidated.

The core potion HUD adaptation passed all 215 JUnit tests, agent smoke startup
and Kotlin formatting on the default JDK, plus a Java 8 test/smoke rerun.
Coverage includes layout bounds, sorting/filtering, formatting and blinking,
legacy configuration merging, editor-only dummy selection, overlay preview
entry/exit ordering, chroma formatting and empty-HUD resize safety.
See [POTIONS_HUD.md](POTIONS_HUD.md). Native potion rendering has not been validated.

The inventory HUD adaptation passed all 247 JUnit tests, agent smoke startup
and Kotlin formatting on the default JDK, plus a Java 8 test/smoke rerun.
Coverage includes grid geometry, player/chest source selection, editor-only
examples, settings persistence, chest snapshot copying and session invalidation,
renamed-chest rejection, native inventory slot access, scaled texture strips,
item decorations and real-client use/close hooks. Close-boundary tests cover
final mutations and containers opened and closed between tick observations.
See [INVENTORY_HUD.md](INVENTORY_HUD.md). Native inventory rendering and actual
server Ender Chest interactions have not been validated.

The tinted-item rendering fix passed 249 JUnit tests, build/format checks and
agent smoke startup on the default JDK, plus Java 8 tests/smoke. A native
LWJGL 2 offscreen framebuffer probe reproduced the missing colour-material
lighting defect (a green vertex-tinted surface became RGB 10/10/10), then
verified the production lighting scope matches vanilla GUI lighting (75/172/32).
It also checked light/material restoration, cache-consistent subsequent toggles,
nesting and injected-failure cleanup with initially enabled/disabled lighting
and a non-default colour-material mode. This is a rendering-state/pixel probe,
not a full in-game grass-block screenshot validation.

The HUD appearance/proportions update passed all 255 JUnit tests, build/format
checks and agent smoke startup on the default JDK, plus Java 8 tests/smoke with
`--rerun-tasks`. Tests cover non-16:9 square dimensions, scaled anchors,
content-sized text boxes, rounded/square backgrounds and updated keystroke/potion
geometry/defaults. See [HUD_APPEARANCE.md](HUD_APPEARANCE.md). No native Minecraft
launch, screenshot comparison or editor drag/resize validation was performed
for this update.

The lunar UI redesign passed all 303 JUnit tests, agent smoke startup and Kotlin
formatting with Java 8 test/smoke runtimes. Coverage includes shared theme and
frames, search/result counts, live module state, scaled controls, dock actions,
small viewports, dragging beneath decorative branding, menu-only font selection,
exception cleanup and embedded legacy settings using their original font
metrics. A final native OptiFine launch reached a local world and rendered all
three redesigned screens with the final JAR. Screenshots were inspected, without
editing module values. Search, navigation and drag interactions have automated
coverage, not an exhaustive final native input pass.

One earlier native run reached a local world but crashed in Apple's Metal OpenGL
renderer during `glClear` in Minecraft's main loop. Its cause is not established
or fixed by the redesign. Later successful runs do not establish that this
intermittent native issue is resolved.

The drawn-bow branding update passed all 305 JUnit tests, agent smoke startup,
Kotlin formatting and the build with Java 8 test/smoke runtimes. Packaged-asset
tests cover the transparent primary, light-theme and small-size textures and
their colours. Native Java 8/x64 LWJGL 2 probes rendered both splash themes,
checked bow/arrow pixels and removal of the old ring, verified unusual GL-state
restoration, and checked texture release at completion. Captures and logs are
under `.cache/icon-concepts/`. This update did not repeat the full OptiFine
client/menu launch, so prior full-client visual validation above applies to
the previous branding only.

The native menu/control redesign passed all 324 JUnit tests, agent smoke startup,
formatting and the build with Java 8 test/smoke runtimes. Coverage includes
real-client ASM and JVM verification, main-menu geometry and hit bounds down to
64×48, warning separation, asymmetric artwork bounds, native slider ranges,
callbacks and release, localisation fallback, and optional OptiFine classes.
Named OptiFine shader-hook registration is also checked locally against the
supplied OptiFine JAR. Official-client artifact checks exclude only that external
OptiFine target, which is not distributed with Minecraft.

Fresh native OptiFine sessions rendered the new main menu and themed options,
including Super Secret Settings and the FOV track/thumb. A game-thread probe
exercised native FOV press/drag/release and restored its normalised value from
0.5 to 0.25 and back to 0.5. Captures and build/launch logs are under
`.cache/main-menu/`. An initial first-frame branding texture warning was fixed
by waiting for the upload; subsequent launches did not log that warning.
The final source change adds the named OptiFine shader-hook path and has full
build/test coverage, but the observed native session used the immediately
preceding artifact. Shader-screen and volume-slider native interaction are not
claimed. An offline Realms connection failure was logged when Realms was opened,
not a successful authenticated Realms validation.

The subsequent copy/icon cleanup passed all 325 tests, agent smoke and the
Java 8 build. Main-menu utility controls are compact vector icons with hover
labels. Tests verify square/scaled hit boxes, native IDs and disabled state,
absence of main-menu taglines and removal of the HUD editor instructions. The
splash tagline was removed from both runtime drawing and the design preview.
A fresh native launch rendered the final icon-only main menu without launch
errors; its capture is `.cache/main-menu/main-cleanup.png`. This cleanup did
not repeat native HUD-editor interaction or capture the splash mid-loading.
The follow-up removes the entire HUD editor header card and its unused layout
geometry, retaining the bottom dock and per-module actions. All 325 tests and
the Java 8 build pass, including header absence, dock navigation and dragging
modules at the former header location. No new native launch was performed for
this header-only change.

Runtime preparation tests use local fixtures and mock downloads. For the real
OS-specific runtime, run `./gradlew prepareClientRuntime`, then supply trusted
OptiFine and x64 Java 8 and use `./gradlew runClient`.

## Native validation

Previous local OptiFine 1.8.9 sessions reached the main menu, a local world,
the retained catalogue/settings screens and equipped armour rendering in
horizontal Custom and Vanilla styles. This is not exhaustive compatibility
coverage. Resource-pack replacements, every armour/text/count mode and all
external UI integrations still need interactive validation. FPS statistics
have automated coverage but have not had a dedicated native interaction pass.
The expanded keystrokes HUD also has automated coverage but has not yet had
native visual/input validation. See [KEYSTROKES_HUD.md](KEYSTROKES_HUD.md).

## Known issues

- Earlier offline/single-player latency HUD updates threw a null-pointer exception
  in `NetworkLatencyAccess.getClientPing` when network/player info was absent.
  The Ping HUD adaptation removes that lookup and uses null-safe connection context
  plus explicit single-player values. A full native offline session has not been rerun.
- An intermittent cold-start ASM class-loading/retransformation deadlock has
  occurred before the game window opens. Successful later launches do not
  establish that it is fixed.
- macOS uses an OptiFine window compatibility patch. OptiFine-specific
  fullscreen resolution overrides are disabled there. Apple Silicon requires
  Rosetta and x64 Java 8 for the bundled legacy Intel natives.
- Runtime preparation uses Mojang's legacy library versions, not a modern
  security-patched launcher's replacements. The launch task applies Mojang's
  Log4j logging configuration and mitigation property. Do not treat the
  development offline identity as authenticated multiplayer.

Historical agent transcripts, screenshots, source backups and reconstruction
notes are not build inputs and are not part of the repository.
