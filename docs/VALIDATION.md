# Manual verification and limitations

A build packages the client JAR but does not launch Minecraft. The LaunchWrapper and injector cutover has not been verified in a native Minecraft session.

## Check experimental vanilla 1.21.10

Use the [local profile installer](../README.md#vanilla-12110-experimental). Select `artemis-1.21.10`
with a separate Game Directory. Check the vanilla title screen and enter a temporary world. Open
Artemis with Right Shift, enable Frame Rate, move it in the HUD editor, and verify that it updates
in-game and that its position persists after restarting. Close the menu with Escape and confirm
that vanilla input resumes. Verify that the unmodified 1.21.10 profile still launches independently.

The HUDs ported beyond Frame Rate build and patch, but have not been checked in-game. In the same
temporary world:

- **Armor:** wear armor and hold a damaged tool. Check icons, durability/count overlays and each
  Extra Info mode. Switch Style to Vanilla in both directions and confirm the hotbar strip is sliced
  and rotated correctly behind the items.
- **Inventory:** check Player slots against the vanilla inventory, then the Vanilla style's
  container texture. Select Ender Chest, open and close a real Ender Chest, and confirm the snapshot
  fills, follows changes made just before closing, and clears after leaving the world. A renamed
  normal chest must not populate it.
- **Coordinates:** compare X/Y/Z and yaw/pitch with the F3 screen, including in third person. Enter
  the Nether and check the Overworld/Nether conversion modes.
- **CPS and Keystrokes:** click each button at a steady rate and compare counts. Rebind attack, use
  and movement to other keys and mouse buttons, and confirm labels (`LSHIFT`, `MOUSE 4`) and
  highlighting follow. Check the jump tile only lights for the local player's real jumps.
- **Mouse Strokes:** in both modes, turn the camera and confirm the trail follows, stops in menus
  and when unfocused, and restarts cleanly after changing world.
- **Resource Pack:** select a texture pack, then two with Ignore Overlay on and off, a pack without
  textures, and a server pack. Check title, description and icon, and the vanilla default.
- **Potions:** apply effects with `/effect`, including an infinite and an ambient beacon effect.
  Check icons, names, amplifiers, durations, filters, blinking and the editor preview.
- **Latency:** compare with the server list ping on a multiplayer server, then check single-player
  behaviour and that the status ping stops after leaving.
- **Reach:** hit mobs at known distances and compare with F3's targeted entity. Hit an item frame
  and an armor stand too.

The tier 3 mods also build, patch and pass JVM verification of the patched classes, but have not
been checked in-game:

- **Toggle Sprint/Sneak:** with vanilla Sneak and Sprint set to Hold, enable both toggles. Tap
  (under 500 ms) Sprint while walking forward and confirm sprint latches until the next tap; hold
  it longer and confirm the toggle does not change. Repeat for Sneak, including crouch speed and
  edge-stopping. Tap and release within one tick. Then set vanilla Sneak and Sprint to Toggle and
  confirm the mod no longer adds anything (vanilla's toggle alone decides). Rebind both keys.
- **Optimizations (Chat):** turn Chat Text Shadow off and on and compare chat lines and the
  "messages pending" indicator. Confirm Chat Background is not listed on 1.21.10, and that
  vanilla's Text Background Opacity still controls the chat background.
- **Entity Culling (1.8.9):** with F3 open, stand behind a solid wall with mobs and chests on the
  other side and compare the `E:` count (entities rendered) with culling on and off. Turn quickly
  around a corner and strafe past doorways: nothing should visibly pop in. Check third person,
  riding, players' nametags through walls (on and off), beacon beams, double chests, glass and
  leaves (fast and fancy). Disable the mod and confirm
  vanilla counts return.
- **Entity Culling (1.21.10):** repeat the 1.8.9 checks (F3's entity count, corners, third person,
  riding, nametags through walls, beacons, double chests, glass and leaves). Also
  check spectator mode (nothing culled, including inside blocks), glowing mobs and the spectator
  highlight key, a guardian's beam and an end crystal's beam aimed past a wall, a leashed mob behind
  a wall with its fence visible, item frames and display entities, and a named mob whose label must
  not linger once it is hidden. The patched-class verify and hook names have been checked offline;
  none of this has been checked in-game.
- **Particle Culling (1.8.9):** F3's `P:` counts live particles, so it does not change; compare the
  frame rate and the profiler pie (F3 + Shift, then `gameRenderer` > `level` > `particles` and
  `litParticles`) instead. Fill the area behind the camera with particles (a spawner, lots of
  `/particle` or rain on a large area), face away and toggle Particle Culling: the particle sections
  should shrink with it on. Then look for pop-in at the screen edges: turn quickly across TNT
  explosions, rain and snow, redstone dust and portal particles, fireworks (flash and sparks), item
  pickups, footsteps and an elder guardian's face, in first and third person and while moving fast.
  Disable the mod and confirm vanilla returns. The patched class has been verified offline only.
- **Chunk Building (1.8.9):** Builder Threads apply only after a game restart (the dispatcher is
  built with `RenderGlobal`), so record the setting before each launch. Compare vanilla (mod off),
  Auto and 1 thread: after joining a world, after `/tp` 1,000 blocks away and while flying in a
  straight line, time how long the render distance takes to fill and watch F3's `C:` chunk-update
  count and the profiler (`gameRenderer` > `level` > `terrain_setup`, `build near` and
  `updatechunks`). The F3 `pC`/`pU`/`aB` dispatcher line shows free buffers (`aB`): it should
  rest at threads + 3 (5 vanilla, 9 for 6 threads). F3+A must not change the thread count (count
  the `Chunk Batcher` threads with `jstack`), and it must not hang. Check CPU usage with 1 thread
  on a low-core setting and with Auto. For Async Nearby Rebuilds, place and break blocks, and
  detonate TNT, in the section the camera is in: with it on, `build near` should vanish from the
  profiler and frame spikes should shrink, and note how late placed and broken blocks appear (a
  frame or more is expected). Turn it off and confirm `build near` returns. Disable the mod and
  confirm vanilla returns after a restart. Offline, the patched `ChunkRenderDispatcher` and
  `RenderGlobal` pass ASM's verifier and re-patching is a no-op, and the patched dispatcher has been
  constructed outside the game: 2/5 off, 8/11 with 8 threads, 6/9 for Auto on 8 cores, 1/4 for 1
  thread, and `stopChunkUpdates` returned each time, even after the setting changed. Nothing has
  been checked in-game.
- **Fast Visibility Search (1.8.9):** the section list must equal vanilla's, so any visible
  difference is a bug. Cost: at render distance 8, 16 and 32, stand still, then turn steadily (hold a
  mouse sweep or ride a minecart loop) with the setting on and off, and compare FPS and the profiler
  (F3 + Shift: `gameRenderer` > `level` > `terrain_setup` > `culling`; 1.8.9 has no `iteration`
  section, the search runs under `culling`). Also compare GC frequency (`jstat -gcutil` or F3's
  memory line) while turning at 32: young collections should drop. F3's `C: drawn/total` must match
  with the setting on and off from the same spot. Correctness: fly through caves and ravines, swim
  under water and lava, stand on the world's top and bottom (Y 255, above 256 and below 0, where the
  search starts from a whole layer), use spectator mode inside stone, sand and glass (inside opaque
  blocks vanilla turns off facing-based culling), and walk across chunk borders quickly and with
  `/tp`, watching for missing sections, holes at the edge of render distance and flicker while
  turning. Check translucent ordering through layers of water and stained glass from several
  angles (it follows `renderInfos` order). Check entities and block entities (chests, signs, banners,
  beacons) still draw and that Entity Culling still behaves, since both iterate `renderInfos`. Change
  render distance and press F3+A while moving (the grid is rebuilt). Disable the mod and confirm
  vanilla. Offline only so far: the real `InjectionEngine` with every 1.8.9 injector patches the obfuscated `RenderGlobal`
  from an unsigned client JAR, re-patching is a no-op (with and without the marker), and both ASM's
  verifier and HotSpot's stack-map verifier accept it (`.cache/visibility-search/`). The adapter has
  not run against the real game.
- **Region Terrain Renderer (1.8.9, milestone 2, default off):** pixels must equal vanilla's, apart
  from sub-pixel seams now that milestone 2 drops the per-section `1.000001` scale. In a
  world with time, weather, mob spawning and clouds frozen and no animated textures in view, take
  F2 screenshots at several poses with the setting off and on (toggle it in place, wait for the
  sections to rebuild) and compare with `compare -metric AE`; repeat with Use VBOs on and off. Then
  toggle the setting mid-game, press F3+A and change render distance in each mode, fly fast across
  region boundaries (every 128 blocks on X and Z) and look for holes, stale sections and wrong
  translucent order; check entities, block entities, particles and the GUI still draw. Offline
  only so far: the full 1.8.9 injector list patches `RenderGlobal`, `ChunkRenderDispatcher` and
  `RenderChunk` idempotently and passes ASM and HotSpot stack-map verification, and a native launch
  with the setting off ran a world without errors (`.cache/region-renderer-m1/`, [RENDERER.md](RENDERER.md#8-milestone-1-what-was-built-and-verified)).
  In game so far (VBOs off, one pose): region mode draws and toggles cleanly, but 9 glass pixels
  differed by 1/255 from vanilla, and the vanilla-vs-vanilla baseline across a reload is still
  missing. VBOs on and render-distance changes are not yet checked.
  Milestone 2 (multi-draw, region-relative positions) is verified offline only: build, core tests,
  idempotent patches and HotSpot verification (`.cache/region-renderer-m2/`). Also record F3 FPS
  with Use VBOs off and on, with the setting off, on, and on with
  `-Dartemis.terrain.multiDraw=false` ([RENDERER.md](RENDERER.md#9-milestone-2-what-was-built-and-verified)).
- **Fast Translucent Sorting (1.8.9 and 1.21.10):** the quad order must equal vanilla's, so any
  visible difference is a bug. With the setting on, look for wrong-order artefacts (far faces drawn
  over near ones, flicker, faces popping as the camera crosses a block boundary) in water (an ocean
  surface, a waterfall and a flooded cave seen from above, below and at the surface), stained glass
  (stacked panes and blocks of several colours) and ice, from many angles while walking, flying and
  turning, in first and third person. Cost: stand beside a large translucent area (a lake or a
  stained-glass wall several chunks wide) at a high render distance and move steadily so sections
  resort; compare frame-time spikes and chunk rebuild hitching with the setting on and off (1.8.9:
  profiler `gameRenderer` > `level` > `terrain_setup` and `updatechunks`; 1.21.10: the F3 frame
  graph). Toggle the setting and the mod while looking at the same scene: nothing should change on
  screen. On 1.21.10 also check translucent entities and items (a stained-glass item, a slime, an
  invisible player's armour), particles in water, the held item in third person, and any GUI that
  uses orthographic sorting. Offline only so far: see
  [OPTIMIZATIONS.md](OPTIMIZATIONS.md#verification-so-far-offline-only) and `.cache/quad-sorter/`.
- **Nametags:** with the mod disabled, confirm vanilla labels, sneaking labels and scoreboard
  lines are unchanged. Enable it and check every control in [NAMETAGS.md](NAMETAGS.md): scale,
  vertical offset, shadow, custom colour (formatting kept), text opacity, background colour,
  opacity, padding and corner radius. Check the label behind a wall (faint see-through pass, as
  vanilla) and while the target sneaks (no through-wall pass). Check Show Own Nametag in third
  person, Show in Inventory, Hide All, and each Visible with F1 switch for a player, a named armour
  stand and a named mob. Check a label on a non-living entity (a named minecart) and a team with
  hidden name tags. Watch for z-fighting between background and text, and inspect corner winding.

Restore the world, settings and HUD positions afterwards and record the evidence path.

## Launch the packaged client

Follow the [standalone runtime instructions](../README.md). Supply Java 8 (x64, or arm64 on macOS) and run:

- `./gradlew :versions:1.8.9:runClient`, which launches vanilla 1.8.9 with `ArtemisTweaker` as its only tweaker. OptiFine is not supported.

Use neither a Java agent nor legacy agent arguments. Check that the original startup screen leads to the original main menu without Artemis branding or progress UI. Open Options and verify that its background, buttons and sliders use native styling.

## Check built-in-only startup

The mod catalogue should show the packaged configurable mods in their existing display order. Toggle a mod in the catalogue, change a value in its settings screen, and move a HUD element in the editor. Restart and confirm all three changes are restored from the existing settings files.

## Check native hooks and shared settings

- Open a local world and check the main menu, native controls (including slider drag and release), Right Shift catalogue, settings, and HUD editor. Verify HUD drag and resize at different GUI scales. Review the launch log for mapping, transformation and linkage errors.
- In the same session, toggle FOV, Item Physics, Legacy Animations, Nametags and relevant Optimizations options. Check that changes take effect without restarting. With the relevant mod disabled or absent, compare against vanilla behaviour. Check unrelated behaviour on the same target class too.
- Check deliberate overrides separately. For Nametags, compare F1 visibility with each entity-type option off and on, and verify that ordinary team, sneaking and invisibility rules still apply. Check the permanent fixes independently of the mod toggles: mouse delay; hit delay, where after a miss in survival the next click attacks immediately and the click that refocuses the window does not; no multi-second freeze from an explicit GC when entering or leaving a world; and resource pack icons of large packs, which should still render, now at 64×64.
- Hit an entity while observing the Reach HUD, then switch worlds. Confirm that hooks affecting HUD state use the current world and registry rather than keeping stale state. Restart once to confirm settings restore correctly.
- For additional feature-specific checks, see [Armour HUD](ARMOR_HUD.md), [FPS HUD](FPS_HUD.md), [Keystrokes HUD](KEYSTROKES_HUD.md), [Latency HUD](LATENCY_HUD.md) and [Resource Pack HUD](RESOURCE_PACK_HUD.md).

## Check the interface redesign

Built and unit-tested only so far; record native runs here. On 1.8.9, at GUI
scales 1 to 4 and with Reduce motion off and on:

- Right Shift: the panel fades and rises in, the Moonshot mark and wordmark
  animate, and cards stagger in. Escape plays the exit before the game returns.
- Rail categories filter and show correct counts. Search shows the empty state.
  Toggles slide and recolour. Cards lift on hover.
- Settings slide in from the right and Back slides the catalogue back. Segmented
  indicators slide. Swatches pick colours and the chip expands the full editor.
  Reset restores defaults but keeps position, scale, lock and enabled state.
- The HUD preview pane matches the in-game HUD and follows setting changes.
- HUD editor: the dock springs up. Selection shows handles and the position chip.
  Grid snaps to 4 GUI units, for moves and resizes. Pink centre guides appear. Shift places freely.
  Arrow keys nudge. Reset restores default layout. Snap and Grid persist after a
  restart.
- Triangles (mark, glyphs) and faded images draw without GL state leaking into
  HUD or world rendering.

High DPI (1.8.9, `-Dpylon.highDpi=true`, on by default in `runClient`): on a
Retina display, check that menus, text and the world render sharp, that Auto GUI
scale keeps menus the same physical size, that clicks land where the pointer is
(menus, HUD drag, native buttons), and that leaving Windowed Fullscreen (F11)
restores the original window size, not double. Not yet verified natively.

Screen input latency (1.8.9): in vanilla menus (Singleplayer, Options, world list, chat,
inventories) and Artemis menus, buttons should react on the frame of the press, matching 1.21.10,
with no one-tick lag. Check that a very fast tap still registers, drags and sliders track the
pointer, typing appears without delay, double-click shift-transfer in containers still works, and
starting a singleplayer world and joining a server from the menu still load normally. Screen
input is drained once per frame in `runGameLoop`. A run on 2026-12-18 loaded that hook without
errors and still started a singleplayer world, but menus still felt slow. That traced to vanilla's
30 FPS menu cap, now raised to the frame limit capped at 60. The menu cap change is
build-verified only: menu animations and the title panorama should look visibly smoother.

On 1.21.10, triangles use the rectangle-scan fallback and images draw opaque at
alpha ≥ 0.5, so the mark and glyphs are slightly stepped and fades on images
are abrupt.

## Check Cached Fancy Clouds (1.8.9)

Optimizations > Clouds > Cached Fancy Clouds (default on). Verified natively on 2026-12-18; evidence
and screenshots are in `.cache/cloud-cache/` and the method is in [OPTIMIZATIONS.md](OPTIMIZATIONS.md#cached-fancy-clouds).

- With Clouds: Fancy, open the Artemis screen (Right Shift), which pauses singleplayer, then go to
  Optimizations and press F2 with the setting on, off and on again. The world behind the panel must
  match between the three captures apart from cloud-edge pixels (a handful in 1.6 M) and the toggle.
- Repeat below the layer (ground), inside it (`/gamemode 3`, `/tp @p ~ 128.5 ~`) and above it
  (`/tp @p ~ 140 ~ 0 40`), then with Use VBOs on. Restore game mode, position and video settings.
- Graphics: Fast still draws fancy clouds through the cache; Clouds: Fast and Off use vanilla's code.
- Leave and rejoin the world, change render distance and reload resources (F3+T): clouds keep
  drawing and the log shows no GL or transformation errors.
- With the setting or the mod off, `renderCloudsFancy` runs unchanged.
- Not yet checked: 3D anaglyph, a dusk or rain colour transition while watching the clouds.

## Check native arm64 Java on Apple Silicon

Verified on 2026-12-22 on an M1 Pro (macOS 27.2). Evidence is in `.cache/arm64-support/`.

- 1.8.9: `./gradlew :versions:1.8.9:runClient -PclientJavaHome=<repo>/.cache/jdk8-arm64/Contents/Home`
  (Azul Zulu 8, `1.8.0_514`, `os.arch = aarch64`). `validateClientRuntime` accepted it,
  `prepareClientRuntime` ran with `--arch aarch64`, and the game reached the main menu: one
  `GuiMainMenu` instance, the client thread in `runGameLoop`, and 1,693 Artemis classes loaded.
  LWJGL extracted and mapped Pylon's arm64 `liblwjgl`, `liblwjgl_opengl`, `libSDL3` and `libopenal`.
  The log's only error, `Couldn't initialize twitch stream`, also appears on x86_64 runs.
- 1.8.9 default: with no Java configured, an arm64 Gradle JVM picks `.cache/jdk8-arm64`.
- 1.8.9 x86_64: `validateClientRuntime` still accepts `.cache/jdk8-x64` Temurin 8 (`-PclientJavaHome`),
  and it rejects a Java 25. An x86_64 game launch was not repeated.
- 1.21.10: `./gradlew :versions:1.21.10:runClient` on arm64 Temurin 25 reached the title screen
  with the `natives-macos-arm64` LWJGL, GLFW and jemalloc libraries loaded. It already
  supported arm64.
- Not verified: joining a world on arm64 1.8.9 through `runClient` (the probe harness in
  `.cache/world-load/` did), input and F11, and an x86_64 macOS run of 1.21.10, whose
  `natives-macos-patch` FreeType selection is build-only.

## Known limitations

- Earlier offline sessions hit a null-pointer exception in `NetworkLatencyAccess.getClientPing` when player or network data was unavailable. The Ping HUD now reads null-safe connection context and explicit single-player values directly from `GameObservations`. Include offline play when verifying latency behaviour.
- The former agent path had an intermittent cold-start ASM class-loading/retransformation deadlock. The new path does not retransform loaded classes, but native cold-start behaviour still needs verification.
- `runClient` loads Pylon 0.3.3 as a Java agent (`-javaagent`), drops Mojang's `org.lwjgl.lwjgl` jars from the classpath and no longer passes `java.library.path` or `org.lwjgl.librarypath`: LWJGL 3 extracts Pylon's bundled natives. Not yet verified natively: F11 borderless entry and exit with Windowed Fullscreen enabled, and input. Installs through the Minecraft Launcher also need Pylon on the client (agent or in place of LWJGL 2).
- Runtime preparation uses Mojang's legacy libraries rather than a modern launcher's patched replacements. The launch task applies Mojang's Log4j configuration and mitigation property. The offline development identity does not establish authenticated multiplayer compatibility.
