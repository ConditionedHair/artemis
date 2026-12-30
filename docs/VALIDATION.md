# Validation

A build compiles, packages and patches. It does not launch Minecraft, so nothing below is proved by one. There are no unit tests.

After any native run, restore the world, settings, inventory and HUD positions, save and quit cleanly, and record the evidence path under `.cache/<task>/`.

## Checked natively

All runs were on macOS arm64. Evidence is in the folder named in each row. Results for culling, HUD Caching and the other [removed performance features](OPTIMIZATIONS.md#what-was-removed) no longer apply.

| Area | What was seen | Not checked |
| --- | --- | --- |
| **1.8.9 on arm64 Java 8**, 2026-12-22, `.cache/arm64-support/` | Reached the main menu with Pylon's arm64 natives. The default Java lookup picks arm64 | Input and F11, an x86_64 launch |
| **1.21.10 on arm64**, 2026-12-22, `.cache/arm64-support/`, `.cache/support-1.21.10/` | Title screen, logo, icons and catalogue fade. `CloseGameEvent` fired once and the game quit cleanly | Other GUI scales, x86_64 macOS |
| **Microsoft login**, 2026-12-23, `.cache/microsoft-login/` | 1.8.9: real sign-in, single player, reused login, no token in the log or process list. 1.21.10: fabricated account only. A rejected login fails the task | A real 1.21.10 sign-in, an expired login, online servers, the IntelliJ configurations, Windows and Linux |
| **Splash screen**, 2026-12-23, `.cache/splash/` | See [Splash screen](#splash-screen) | See the same section |
| **Shared hook forms**, 2026-12-24, `.cache/hook-points/` in the main checkout | All 86 patched classes link on a JVM, and every changed instruction is a callback's new arguments or name. On both versions: the jump tile, reach, the Ender Chest HUD, and entity culling going from 1 to 4 pigs when off. | Custom capes, cached clouds after a world change, block entity culling by count |
| **Input, jump, attack and container events**, 2026-12-24, `.cache/hook-points/stage3/` in the main checkout | The patched classes of both versions are identical to the build before. The same scripts gave the same results on both builds: CPS for clicks, holds, repeats, rebinding and an unbound Attack, typing in the Modules search, the jump tile, reach, and the Ender Chest HUD after closing and after leaving the world with the chest open. On 1.8.9, a key or button ends the splash early, and HUD Caching refreshes in the frame after each press or release. In single player, jumps and 1.8.9 attacks from the server thread are ignored. Before this change Reach accepted the server's copy of an attack and measured again. | A physical keyboard and mouse, multiplayer, Windows, Linux, x86_64 macOS |
| **Rules shared by both versions**, 2026-12-24, `.cache/hook-points/stage4/` in the main checkout | See [Shared rules](#shared-rules) | See the same section |
| **Component UI engine**, 2026-12-25, `.cache/zabu-engine/` | See [Component UI engine](#component-ui-engine) | See the same section |
| **Canvas HUDs, and vanilla menus restored**, 2026-12-26, `.cache/remove-replacements/game/` | See [Canvas HUDs and vanilla menus](#canvas-huds-and-vanilla-menus) | See the same section |
| **Waypoints**, 2026-12-27, `.cache/waypoints/run/` | Both versions, simulated input, copied game folders: beam and label on a marked pillar from the front, turned, side, above, third person and while walking, through a wall, hidden with F1 and in another world or dimension. Creating, hiding, deleting, opening Edit, rebinding, the border and the last death waypoint | Servers, LAN, Realms, saving an edit, dying twice, other GUI scales, nausea, Maximum Distance, Windows and Linux |
| **3D Skin Layers**, 2026-12-28, `.cache/skin-layers/run/` | See [SKIN_LAYERS.md](SKIN_LAYERS.md#verification) | See the same section |
| **Performance features removed**, 2026-12-30, `.cache/remove-performance/` | See [Performance features removed](#performance-features-removed) | See the same section |
| **Old Animations**, 2026-12-29, `.cache/legacy-animations/` | See [LEGACY_ANIMATIONS.md](LEGACY_ANIMATIONS.md#verification) | See the same section |
| **Freelook**, 2026-12-30, `.cache/freelook/` | 1.8.9 vanilla and OptiFine, and 1.21.10 vanilla, with simulated input in copied game folders: 23 checks each of hold, toggle, every perspective, the inverted axes, the pitch limit, a perspective change while looking, opening a screen, and the mod off. The rendered camera pointed where expected and the player kept its rotation | A physical keyboard and mouse, F5 pressed by hand, Smooth Camera's movement, sunrise fog, riding, 1.21.10 on Fabric beyond `verifyMixins`, servers, Windows and Linux |
| **Per-frame screen input**, 2026-12-18 | The hook loads and a world starts | The raised menu frame limit |

These runs predate the December 2026 cleanup, which removed the legacy settings view and moved the input, platform and injector code. That cleanup was checked by building both clients and comparing the patched 1.8.9 bytecode with the previous build. On 2026-12-23 both clients also started offline and loaded their resources with no Artemis error in the log (`.cache/cleanup/native/`). **No world was entered and nothing was checked on screen.** Start with input, mouse motion, the Ender Chest view, Reach, the Legacy Animations first-person view and the settings menus.

### Performance features removed

The builds before and after ran the same script in copies of one game folder, opened a flat single-player world and were compared by eye. A test agent that is not in the source drove them.

- **Both versions:** the world, clouds, hotbar, hand, the FPS HUD, the Modules menu and the HUD editor match, and on 1.8.9 also the CPS and Armor HUDs. A settings file saved by the old Optimizations mod loaded with both chat options off, and kept the removed keys when saved again.
- **Chat:** the text shadow on both versions and the background on 1.8.9 changed at once when switched on.
- **Not checked:** frame times, a normal generated world, water and stained glass, pumpkin, portal and vignette overlays, the other HUDs, servers, a physical mouse or keyboard, Windows, Linux and x86_64 macOS.

### Hooks ported to Mixin

`verifyMixins` applies all 27 mixins on 1.8.9, vanilla and OptiFine, and all 21 on 1.21.10, vanilla and Fabric. A mixin broken on purpose made it fail.

On 2026-12-30 the build before the port and the agent build ran the same script in copies of one flat world. Test players were placed by a test agent that is not in the source. Screenshots were compared by eye, with the mods off and on.

- **Both versions:** nametags, capes, skin layers, player heads, waypoints, HUDs, chat, the survival inventory, and the jump, attack, key and container events.
- **1.8.9:** Old Animations in first and third person, hurt shake, red armor, health flashing, item physics, custom FOV, the menu frame limit, the hit delay, mouse look and pack icon scaling.
- **1.21.10:** the elytra without a cape texture, and the loading screen during a reload.
- **OptiFine** differs only by its own shorter cape while sneaking and its own cosmetics.
- **After the old injectors and launch code were deleted**, all four setups were run again and still match. The development client reaches the title screen on both versions.
- **Loaders:** the development client reaches the title screen with `optifine`, `fabric` and vanilla, and Fabric loaded a test mod from the `mods` folder.
- **Fabric mods:** 1.21.10 with Sodium 0.7.3, Lithium 0.20.1, EntityCulling 1.12.3 and Fabric API 0.138.4 looks the same as Fabric alone in every scene, and all 17 mod settings pages open, save and reload. With players behind a wall, EntityCulling skips them while their name tags keep the Artemis style and waypoints stay visible. Frame rates, a normal generated world and Sodium's settings screen were not checked.
- **1.8.9 splash:** the moon, lockup and title appear in order through the development client.
- **Not checked:** Microsoft login through the development client, a Minecraft Launcher install, a cape's elytra texture, Use Items While Digging, Ender Chest contents, Toggle Sprint and Sneak, frame times, servers, other Fabric mods, a physical mouse or keyboard, Windows, Linux and x86_64 macOS.

### Slimmer libraries

Replacing json-io and shrinking Kotlin took `Artemis.jar` from 6.47 MB to 2.99 MB on 2026-12-30.

- **Settings:** the json-io store and the new one read 11,394 saved files (100 distinct) identically, and each reads what the other saves. Files without a shared color are written byte for byte the same.
- **Kotlin:** every Kotlin and core member the version JARs refer to is present, and `core` lost no class.
- **In game:** the scripted scenes match in all four setups. The HUD editor, the Modules menu and every mod's settings open, save and load again.
- **Not checked:** clicking through the menus by hand, and the items listed above.

### Splash screen

Checked with temporary probes that read the game's own framebuffer. They are not in the source.

| Measure | Without | With |
| --- | --- | --- |
| 1.8.9 launch to title, median of 7 alternating launches | 1679 ms | 1811 ms (+7.9%, limit 10%) |
| 1.8.9 largest frame gap in those launches | No frames until the title | 188 ms (target 250 ms) |
| 1.21.10 overlay cleared, median of 3 alternating launches | 3089 ms | 3189 ms (+3%, within the spread of the runs) |
| 1.21.10 largest frame gap in those launches | 343 to 390 ms | 343 to 390 ms |

- **Both versions:** the moon, lockup, reveal and title look right, with no vanilla logo. Also checked with Reduce motion, at GUI scales 1 to 4, in small and very wide windows, resized while loading, minimised and restored while loading, and with a forced failure.
- **1.8.9:** every loading stage is counted. A pack with 2086 sprites holds the moon without moving it back. A click during the ending opens the screen underneath. A pack change inside a world shows no splash.
- **1.21.10:** a reload in a world fades in and waxes. A second reload during the ending starts a new animation.
- **Gaps over 250 ms on 1.8.9:** 395 ms in the mipmap stage while minimised and restored, in a slowed run that also saved screenshots, and up to 361 ms in other screenshot runs. A forced failure draws nothing for 612 ms.
- **Not checked:** Windows, Linux, x86_64 macOS, fullscreen, a slow disk or first launch, the ending when Quick Play opens a world at startup, and F3+T pressed by hand on 1.21.10, where the reload was called directly.

### Shared rules

The patched classes of both versions are identical to the build before. The same scripts ran on both builds, in copies of the game folder, with temporary probes that are not in the source. Results matched unless noted.

- **Server ping:** a fast server, one that answers after 400 ms, a closed port, an unknown address, and closing during a ping. Calling the shared class directly also covered a pong without an answer, a send that fails and closing while still connecting.
- **Ender Chest:** open, closed, a renamed chest, reopened with other contents, the Nether, leaving with the chest open, and rejoining.
- **Nametags:** off, on, Hide All, no background, each F1 switch, third person with and without your own label, sneaking, and the survival inventory. Pictures were compared by eye, because two runs of the same build also differ by a few pixels.
- **Entity Culling:** the type and number of hidden entities and block entities behind a solid wall, with culling, Block Entities and Nametags Through Walls on and off, Hide All on, riding and in spectator mode. 1.8.9 culls in spectator mode and 1.21.10 does not, as before.
- **Other hooks:** chat text shadow, and on 1.8.9 the chat background, FOV, a cape, dropped items, the old item position, Old Block Hitting and the red armour tint.

| Median frame with 300 pigs in view and Entity Culling on, 3 alternating runs of 600 frames | Before | After |
| --- | --- | --- |
| 1.8.9 | 8.56 to 8.64 ms | 8.54 to 8.73 ms |
| 1.21.10 | 2.16 to 2.30 ms | 2.19 to 2.32 ms |

- **Known, unchanged:** on 1.8.9 a named armour stand behind a wall is culled even with Nametags Through Walls on.
- **Not checked:** a second player, a real server, a team with hidden names, culling at corners and doorways, in third person, with double chests, glass, leaves, glowing mobs, beams, leashes, beacons and other tracing distances, a physical keyboard and mouse, Windows, Linux and x86_64 macOS.

### Component UI engine

The zabu-style components in `ui.component` replaced `ui.retained`, and every menu and the HUD editor moved to them. The builds before and after ran the same scripts in copied game folders on macOS arm64, with temporary probes that are not in the source. All input was simulated. Every patched Minecraft class is identical to a build of the commit before.

- **Menus, both versions:** the Modules menu, its categories, search, card hover, toggles and Tab order, and the FPS, Armor, Keystrokes (1.8.9) and Optimizations (1.21.10) settings are pixel-identical inside the panel, including scrolling, keyboard changes, slider drags, swatches, colour bars and Reset. The saved settings files are the same afterwards.
- **HUD editor, both versions:** selecting, nudging, dragging, snapping, Grid, Snap, Reset, locking, removing, opening settings and Done match. On 1.8.9, resizing by a handle gives the same scale. One intended difference on 1.8.9: a dock button no longer keeps its hover highlight when a drag starts elsewhere.
- **Not checked:** resizing by a handle on 1.21.10, which runs the same core code, the reversed directions, `Align.END` and `Justify.END`, frame times, a physical mouse or keyboard, Windows, Linux and x86_64 macOS.

### Canvas HUDs and vanilla menus

HUDs, the HUD editor and the settings preview moved from `ui.element` to `Canvas`, and everything that restyled or replaced Minecraft's screens was removed. The builds before and after ran the same scripts in copied game folders on macOS arm64, with a temporary probe that is not in the source. All input was simulated.

- **HUDs, both versions:** every HUD in four mixes of settings, scale and corner radius, in the world and as previews in the editor. Text, items and layout match. The differences are single pixels on rounded corners, the live FPS value, the enchantment glint, and the order of effects in Native sorting, which follows the game's own unordered map.
- **HUD editor, both versions:** selecting, nudging, dragging, snapping, Grid, Snap, locking, removing, Reset and Done end with the same saved settings. On 1.21.10 the pictures differ only on rounded corners. On 1.8.9 the generated world differs behind the editor, so its pictures were not compared exactly.
- **Settings preview:** a HUD whose preview differs in size from its live content is now centred. Before, Armor without armour on spilled out of the preview panel, and Coordinates sat 7 pixels off.
- **Vanilla screens:** options, controls, language, worlds, servers, sound, video and packs open as Minecraft's own classes on both versions. On 1.8.9 they are pixel-identical to the build before with Styled menus off. On 1.21.10 the moving background prevents an exact comparison. Right Shift and Escape still open and close the HUD editor.
- **Not checked:** chroma, a real Ender Chest in the Inventory HUD, HUD Caching, frame times, death and disconnected screens, a physical mouse or keyboard, Windows, Linux and x86_64 macOS.

### Measured HUD layouts

Armor, Potions, Coordinates, Keystrokes and Resource Pack moved to `MeasuredHud`, and the potion and armour layout maths was split up with enums in place of option numbers. A temporary harness, not in the source, drew the old and new `core` through a recording renderer with a fake platform.

- **Same drawing:** 4,000 random cases of settings, positions, scales and content for each of the five HUDs, drawn by the overlay and directly with and without preview content, gave identical sizes and renderer calls to six decimals. The settings were given as stored indexes, so saved choices still mean the same.
- **Less work:** Armor and Potions read their content once per draw, down from up to 13 times.
- **Not checked:** either game, chroma, blinking, key fades, per-tick keys, the settings preview panel and frame times.

### Split HUD editor

`HudEditorScreen` was split into `ui.hud.editor`. The same kind of temporary harness replayed 300 random sessions, 21,756 frames, through the old and new editors: grabbing, moving, resizing, nudging, Shift, Escape, the dock and the toolbar, with Snap and Grid on and off.

- **Same behaviour:** every frame gave the same positions, anchors, scales, locks, preferences and renderer calls, to two millionths. The one difference is the order the four resize handles are drawn in, which only shows if they overlap.
- **Not checked:** either game and a physical mouse or keyboard. If a HUD is exactly midway between two snap edges, the old choice depended on hash order and the new one takes the first.

### Shared tags, colours and reset

The FPS, CPS and Reach HUDs share `HudTag`, colour copies moved to `util/Colors.kt`, and both Resets moved onto the mods. The same kind of temporary harness compared `core` with the build before.

- **Same drawing:** random settings for the FPS, CPS, Reach and Ping HUDs, the Modules menu, the settings of every mod except Inventory and Mouse Strokes, the splash with and without its fade, and 200 HUD editor sessions. Whether the live FPS HUD is hidden by its quality range depends on real frame times and varied between runs of the same build, so only cases drawn by both were compared.
- **One intended change:** Reset in the Nametags settings now restores Scale. It was skipped because it shares a key with the HUD scale.
- **Not checked:** either game, chroma colours, and Mouse Strokes.

### Split Modules screen

`ModCatalogScreen` was split into `ui.screen.catalog`. The same kind of temporary harness replayed 300 random sessions, 26,873 frames, through the old and new screens: categories, cards, toggles, settings and back, search, scrolling, Tab, Enter, Escape, Reduce motion and Edit HUD layout, at three window sizes, in and out of a world.

- **Same behaviour:** every frame made the same renderer calls and left the same modules enabled.
- **Not checked:** either game and a physical mouse or keyboard.

## Checked offline only

The patched classes pass bytecode verification and patching twice changes nothing, but these have not been checked in-game: the 1.21.10 HUDs and mods other than Frame Rate.

## Smoke test, both versions

1. Launch and watch the splash: the moon waxes without going back, becomes the logo, and fades to the title screen. On 1.8.9, click during the ending and check the click lands. Resize once while loading.
2. Check that the title screen, menus and options look like vanilla. Read the log for mapping, transformation and linkage errors.
3. Enter a temporary world and press Right Shift. Enable a mod, change a setting and move a HUD. Restart and check all three were kept.
4. Close the menu with Escape and check that game input resumes.
5. Toggle several mods in one session. Each should take effect at once, and vanilla should return when it is off.
6. On 1.21.10, press F3+T in a world, and again during the ending. The splash fades in each time.
7. On 1.21.10, check that the unmodified 1.21.10 profile still launches.

## Menus and HUD editor

At GUI scales 1 to 4, with Reduce motion on and off:

- Panels, cards and the logo animate in, and Escape plays the exit.
- Search, its empty state, category counts, Back, Reset, choices, colour swatches and the preview pane work.
- In the editor, check dragging, resizing, Grid, Snap, Shift, arrow keys, locking and Reset. Snap and Grid persist after a restart.
- Triangles have clean edges and clip inside scrolled lists, and no GL state leaks into the HUD or world.
- **1.8.9:** clicks react on the frame of the press, very fast taps register, and double-click shift-transfer works. On a Retina display text is sharp and clicks land under the pointer. Leaving fullscreen with F11 restores the original window size.

## Gameplay mods and HUDs

- **3D Skin Layers:** vanilla unchanged while off. Then you and others on a server, worn and placed heads, wide, slim and old 64x32 skins, each toggle, Minecraft's Skin Customization, the distance limit, and a resource reload.
- **Armor:** both styles in both directions, durability text, and changing item and arrow counts.
- **Capes:** Artemis has no cape mod. Mojang capes look like vanilla on every setup, and OptiFine capes show only on 1.8.9 with OptiFine.
- **Coordinates:** compare with F3, including third person, both sides of zero and the Nether conversion.
- **CPS and Keystrokes:** steady clicking, holding, and rebinding to other keys and mouse buttons, including Right Control. The jump tile lights only for your own jumps.
- **Chat:** Text Shadow on both versions and Background on 1.8.9, then vanilla with the mod off.
- **FPS:** each token.
- **Freelook:** hold and toggle, each perspective, both inverted axes, F5 while looking, opening a screen while looking, and turning all the way round next to hills to see that no chunks are missing.
- **Inventory:** compare with the real inventory. Open and close a real Ender Chest, then a renamed chest, then leave the world.
- **Latency:** single player, a server, and disconnecting during a ping. Include offline play, which once caused a null pointer error here.
- **Mouse Strokes:** both modes, stopping in menus and on lost focus.
- **Nametags:** vanilla unchanged while off. Every control in [NAMETAGS.md](NAMETAGS.md), behind walls, while sneaking, on armour stands and named mobs, and a team with hidden names.
- **Potions:** `/effect` with infinite and ambient effects, filters, sorting and blinking.
- **Reach:** mobs, an item frame and an armour stand at known distances.
- **Resource Pack:** two packs with Ignore Overlay on and off, a pack without textures and a server pack.
- **Toggle Sprint/Sneak:** a tap under 500 ms latches and a longer hold does not. A tap within one tick counts. On 1.21.10, vanilla's own Toggle option takes over.
- **1.8.9 only:** FOV, Item Physics, Legacy Animations and Borderless Window, including F11 with Pylon.
- **Permanent 1.8.9 fixes:** after a miss in survival the next click attacks, the click that refocuses the window does not, there is no long freeze entering or leaving a world, and large pack icons still show.

## Known limitations

- 1.8.9 can freeze on Save and Quit to Title. Vanilla stops the integrated server when the player disconnects, and if that finishes first, `IntegratedServer.initiateShutdown` waits for a task that never runs. It happened with and without the shared hook forms.
- Pylon in a Minecraft Launcher install has not been verified.
- 1.21.10 logs a session token only if Realms rejects it as malformed, because the server's error quotes it.
- The offline development user cannot join online-mode servers.
