# Validation

A build compiles, packages and patches. It does not launch Minecraft, so nothing below is proved by one. There are no unit tests.

After any native run, restore the world, settings, inventory and HUD positions, save and quit cleanly, and record the evidence path under `.cache/<task>/`.

## Checked natively

All runs were on macOS arm64. Evidence is in the folder named in each row.

| Area | What was seen | Not checked |
| --- | --- | --- |
| **1.8.9 on arm64 Java 8**, 2026-12-22, `.cache/arm64-support/` | Reached the main menu with Pylon's arm64 natives. The default Java lookup picks arm64 | Input and F11, an x86_64 launch |
| **1.21.10 on arm64**, 2026-12-22, `.cache/arm64-support/`, `.cache/support-1.21.10/` | Title screen, logo, icons and catalogue fade. `CloseGameEvent` fired once and the game quit cleanly | Other GUI scales, x86_64 macOS |
| **Cached Fancy Clouds**, 2026-12-18, `.cache/cloud-cache/` | On and off differ by 3 to 22 of 1.6 M pixels, all on cloud edges, below, inside and above the layer, and with Use VBOs on | Anaglyph, a dusk or rain transition |
| **Region Terrain Renderer**, 2026-12-17, `.cache/region-renderer-m1-premerge/` | See [RENDERER.md](RENDERER.md#verification) | Visual parity and speed of multi-draw |
| **Microsoft login**, 2026-12-23, `.cache/microsoft-login/` | 1.8.9: real sign-in, single player, reused login, no token in the log or process list. 1.21.10: fabricated account only. A rejected login fails the task | A real 1.21.10 sign-in, an expired login, online servers, the IntelliJ configurations, Windows and Linux |
| **Capes**, 2026-12-23, `.cache/capes/native/` | See [CAPES.md](CAPES.md#verification) | Other players on a server |
| **Splash screen**, 2026-12-23, `.cache/splash/` | See [Splash screen](#splash-screen) | See the same section |
| **Styled controls**, 2026-12-23, `.cache/controls/` | See [Styled controls](#styled-controls) | See the same section |
| **Styled lists and hold to delete**, 2026-12-24, `.cache/controls/stage2/` | See [Styled lists](#styled-lists) | See the same section |
| **Worlds screen in core**, 2026-12-24, `.cache/worlds/` | See [Worlds screen](#worlds-screen) | See the same section |
| **Shared hook forms**, 2026-12-24, `.cache/hook-points/` in the main checkout | All 86 patched classes link on a JVM, and every changed instruction is a callback's new arguments or name. On both versions: styled and vanilla menus, the worlds screen and Back, one connection per play click, server deletion only after a full hold, the modules button, the jump tile, reach, the Ender Chest HUD, and entity culling going from 1 to 4 pigs when off. On 1.21.10, holding Enter deletes one server | Custom capes, cached clouds after a world change, command completion, block entity culling by count |
| **Shared widget and sprite hooks on 1.21.10**, 2026-12-24, `.cache/hook-points/stage2/` in the main checkout | See [Shared widget and sprite hooks](#shared-widget-and-sprite-hooks) | See the same section |
| **Input, jump, attack and container events**, 2026-12-24, `.cache/hook-points/stage3/` in the main checkout | The patched classes of both versions are identical to the build before. The same scripts gave the same results on both builds: CPS for clicks, holds, repeats, rebinding and an unbound Attack, typing in the Modules search, the jump tile, reach, and the Ender Chest HUD after closing and after leaving the world with the chest open. On 1.8.9, a key or button ends the splash early, and HUD Caching refreshes in the frame after each press or release. In single player, jumps and 1.8.9 attacks from the server thread are ignored. Before this change Reach accepted the server's copy of an attack and measured again. Play connects once per click, and on 1.21.10 holding Enter deletes one server | A physical keyboard and mouse, multiplayer, Windows, Linux, x86_64 macOS |
| **Rules shared by both versions**, 2026-12-24, `.cache/hook-points/stage4/` in the main checkout | See [Shared rules](#shared-rules) | See the same section |
| **Per-frame screen input**, 2026-12-18 | The hook loads and a world starts | The raised menu frame limit |

These runs predate the December 2026 cleanup, which removed the legacy settings view and moved the input, platform and injector code. That cleanup was checked by building both clients and comparing the patched 1.8.9 bytecode with the previous build. On 2026-12-23 both clients also started offline and loaded their resources with no Artemis error in the log (`.cache/cleanup/native/`). **No world was entered and nothing was checked on screen.** Start with input, mouse motion, the Ender Chest view, Reach, the Legacy Animations first-person view and the settings menus.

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
- **Worlds and Modules screens:** play, create, edit, recreate, delete, search, resizing while open, and the fallback after a forced failure.
- **Nametags:** off, on, Hide All, no background, each F1 switch, third person with and without your own label, sneaking, and the survival inventory. Pictures were compared by eye, because two runs of the same build also differ by a few pixels.
- **Entity Culling:** the type and number of hidden entities and block entities behind a solid wall, with culling, Block Entities and Nametags Through Walls on and off, Hide All on, riding and in spectator mode. 1.8.9 culls in spectator mode and 1.21.10 does not, as before.
- **Other hooks:** chat text shadow, and on 1.8.9 the chat background, FOV, a cape, dropped items, the old item position, Old Block Hitting and the red armour tint.

| Median frame with 300 pigs in view and Entity Culling on, 3 alternating runs of 600 frames | Before | After |
| --- | --- | --- |
| 1.8.9 | 8.56 to 8.64 ms | 8.54 to 8.73 ms |
| 1.21.10 | 2.16 to 2.30 ms | 2.19 to 2.32 ms |

- **Known, unchanged:** Old Block Hitting still restarts swings after Old Animations is turned off, because `shouldSwingWhileUsing` does not check `enabled`. On 1.8.9 a named armour stand behind a wall is culled even with Nametags Through Walls on.
- **Not checked:** a second player, a real server, a team with hidden names, culling at corners and doorways, in third person, with double chests, glass, leaves, glowing mobs, beams, leashes, beacons and other tracing distances, a physical keyboard and mouse, Windows, Linux and x86_64 macOS.

### Styled controls

Checked with temporary probes that sent mouse and keyboard events through the game's own handlers, in copies of the game folder. They are not in the source.

| Median frame on Video Settings in a world, 3 alternating runs of 600 frames | Off | On |
| --- | --- | --- |
| 1.8.9 | 1.09 to 1.10 ms | 1.41 to 1.54 ms |
| 1.21.10 | 1.73 to 1.84 ms | 1.99 to 2.05 ms |

- **Both versions:** title, pause, options, video, sound, skin, controls, create world, worlds and servers screens. Dragging sliders, clicking switches and cycles, and values kept after reopening. Rebinding, a conflict, unbinding, a mouse button and Reset. Typing in fields. French and Japanese. Reduce motion. A forced failure logs once and gives vanilla controls. Beacon, villager and creative screens stay vanilla, as do Achievements on 1.8.9. The modules button opens the catalogue, which closes back to the game.
- **1.21.10 only:** Tab focus, tooltips, the title fade, clipping in scrolled lists, checkboxes and the command block field.
- **Also redrawn by the shape batching, on both versions:** the HUD, Modules screen and splash.
  - **1.8.9:** the HUD and Modules screen were compared by eye. The splash was drawn on a fixed clock by the build before this change and by this one: 35 frames from the first crescent to the fade are pixel-identical, also with Reduce motion and after a resize while loading. The ending leaves the GL state it found. Real launches show the moon, logo and fade to the styled title screen, with no `[Artemis]` failure.
  - **1.21.10:** the HUD, Modules screen and splash were compared by eye.
- **Not checked:** click sounds, the narrator and the mouse cursor shape, VSync clicked by hand (it blocks a hidden test window with the style off too), the demo intro, server dialogs, online servers, Realms, Windows, Linux and x86_64 macOS. The timing predates the last review fixes, which did not touch drawing.

### Styled lists

Checked like the styled controls, with throwaway worlds and local fake servers. All input was simulated.

| Median frame, middle of 3 alternating runs of 600 frames | Off | On |
| --- | --- | --- |
| 1.8.9 worlds, servers, packs | 1.29, 1.54, 2.09 ms | 1.40, 1.80, 1.91 ms |
| 1.21.10 worlds, servers, packs | 2.26, 2.36, 2.35 ms | 2.34, 2.07, 2.28 ms |
| 1.21.10 command completion, create world tabs | 1.55, 1.81 ms | 1.50, 1.92 ms |

The list runs vary by up to 0.7 ms between repeats, so read them only as "under the 0.5 ms limit".

- **Both versions:** world, server, pack, language and statistics lists. The play button starts a world or joins a server once, and a click where it would be on an unselected row only selects. Turning packs on and off and reordering them, dragging the scrollbar, long names, page arrows, five ping levels and a failed ping. Japanese. A forced failure inside `ListPainter` logs once and gives vanilla lists. Styled menus off gives vanilla lists.
- **1.8.9 only:** a double click on a world, and a row cut by the list edge.
- **1.21.10 only:** tabs, command completion and usage lines, tooltips, older and newer server versions, the high-contrast pack.
- **Hold to delete, both versions:** a click, a release or slide off at about 0.9 s, Escape and a switched window delete nothing. A full hold deletes the selected world or server, and holding on deletes nothing else. A frozen game does not finish a hold. A failure during a hold deletes nothing. Styled menus off asks as before.
- **Hold to delete, 1.21.10:** Enter and Space with key repeats delete one server each and join none. The narrator brings back the confirmation. The switched window was simulated by clearing the game's active flag.
- **Not checked:** a physical mouse or keyboard, LAN rows, a world that needs recovery, Realms upload, click sounds, the mouse cursor shape, the hold fill with Reduce motion on 1.8.9, Windows, Linux and x86_64 macOS.

### Worlds screen

Run on macOS arm64 in copied game folders with throwaway worlds. All input was simulated by a probe, and the 1.8.9 window was marked active by the probe. This replaces the worlds rows above, which describe the hooks that were removed.

| Median frame in a world, middle of 3 alternating runs of 600 frames | Minecraft's, unstyled | `WorldsScreen` |
| --- | --- | --- |
| 1.8.9, 3 worlds and 200 worlds | 1.12, 12.04 ms | 1.21, 1.37 ms |
| 1.21.10, 3 worlds and 200 worlds | 1.94, 2.11 ms | 2.10, 2.32 ms |

- **Playing, both versions:** the row button, the bottom button, a double click and Enter start one world each. A click where the button would be on an unselected row only selects, and two slow clicks do not play.
- **Forms, both versions:** create, edit or rename, and recreate, each cancelled, return to the same host with the selection kept. Back reaches the title.
- **Deleting, both versions:** a click, release or slide off at about 0.9 s, a frozen game, Escape, an inactive window, and a search that hides the world delete nothing. A full hold on one of two worlds with the same name removes only its folder, and holding on removes nothing else. Enter and Space with key repeats delete one world and start none, and a Space still held types nothing.
- **Search, both versions:** typing in the middle, Backspace, Delete, Home, End, Shift selection, select all, copy, cut and paste, a text longer than the field, and any case.
- **Lists, both versions:** 0 and 200 worlds, wheel, scrollbar, arrow keys, a long name with its tooltip, a Japanese name and language, GUI scales 1 to 4, and resizing with the selection kept.
- **Unusual worlds:** locked, newer, older and damaged on 1.21.10, with Minecraft's buttons, and warnings on hover for the locked and newer ones. An old-format world on 1.8.9.
- **Fallback, both versions:** Styled menus off before and while open, and the narrator likewise on 1.21.10. A forced failure while drawing during a hold, and in a click, logs once, opens Minecraft's screen and deletes nothing. So does one in Minecraft's own edit action on 1.21.10.
- **Others:** the servers, packs, languages and statistics lists were compared by eye. The HUD editor and the Modules menu open, module search types and deletes, and Escape closes them, on both versions.
- **Offline:** applying the injectors twice to the patched `Minecraft` class of each version changes nothing.
- **Not checked:** a physical mouse or keyboard, submitting create, edit or recreate, playing a locked, newer or old-format world, click sounds, the mouse cursor shape, Quick Play, Realms, a failed world listing, Windows, Linux and x86_64 macOS.

### Shared widget and sprite hooks

Two hooks replaced nine 1.21.10 injectors. The builds before and after ran the same scripts in copied game folders, with a still title background. All input was simulated.

| Median frame, middle of 3 alternating runs of 600 frames | Before, off and on | After, off and on |
| --- | --- | --- |
| In a world with no screen | 2.29, 2.26 ms | 2.15, 2.16 ms |
| Video Settings | 1.98, 2.22 ms | 1.98, 2.14 ms |

- **Bytecode:** all 34 patched classes link on a JVM. Apart from the nine classes that are vanilla again and the two new targets, only `OnlineServerEntry` changed: its seven sprite calls are vanilla's. The 1.8.9 classes are identical.
- **Pictures:** 32 screens, and six more of the pack and server arrows, match the build before. The only differences also appear between runs of that build: a blinking caret, the title fade, and small colour steps in the blurred world. The screens include multi-line fields, an item with its own tooltip frame, container screens, and Styled menus off.
- **Use:** checkboxes, the scrollbar thumb, page arrows, tabs, the difficulty lock, the language and accessibility buttons, and pack and server arrows do what they did before. Render Distance keeps its old value while dragged and changes after the delay. GUI Scale changes at once.
- **Failures:** one forced in a tab, an icon button, a checkbox and the tooltip panel logs once and gives vanilla drawing, including the tooltip's background and frame.
- **Nesting:** in key binds, video settings, servers and a multi-line field, the current widget was the scrolled one each time its scrollbar was drawn.
- **Not checked:** Realms buttons, which need an account, a physical mouse, the mouse cursor shape, resource packs that replace these sprites, Windows, Linux and x86_64 macOS.

## Checked offline only

The patched classes pass bytecode verification and patching twice changes nothing, but these have not been checked in-game: the Entity Culling cases listed under [Shared rules](#shared-rules), Particle Culling, Builder Threads, Async Nearby Rebuilds, Fast Visibility Search, Fast Translucent Sorting, Text Mesh Cache, HUD Caching, and the 1.21.10 HUDs and mods other than Frame Rate and Capes.

`QuadSorter` matched both vanilla sorts on 7,225 seeded arrays, and the patched sorters matched vanilla's output on thousands of runs.

## Smoke test, both versions

1. Launch and watch the splash: the moon waxes without going back, becomes the logo, and fades to the title screen. On 1.8.9, click during the ending and check the click lands. Resize once while loading.
2. Check that the title screen, menus and options show Artemis controls, and that Styled menus off restores vanilla. Read the log for mapping, transformation and linkage errors.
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

- **Armor:** both styles in both directions, durability text, and changing item and arrow counts.
- **Capes:** Mojang capes unchanged and nothing sent to `s.optifine.net` while off. Then a player with an OptiFine cape, one with only a Mojang cape and one with neither. Transparent capes, the Cape setting, invisibility, rejoining, and elytra on 1.21.10.
- **Coordinates:** compare with F3, including third person, both sides of zero and the Nether conversion.
- **CPS and Keystrokes:** steady clicking, holding, and rebinding to other keys and mouse buttons, including Right Control. The jump tile lights only for your own jumps.
- **FPS:** each token, and CSV rows only while recording. `FramePhases.discarded` stays flat.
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

## Optimizations

For each: compare with the setting off, then with the mod off, which must restore vanilla.

- **Entity Culling:** F3's entity count drops behind a wall. Nothing pops in at corners or doorways. Check third person, riding, nametags through walls, beacons, double chests, glass and leaves. On 1.21.10 also check spectator mode, glowing mobs, guardian and end crystal beams, and leashes.
- **Particle Culling:** F3's `P:` does not change, so compare the profiler's `particles` section while facing away from many particles. Look for pop-in at screen edges with explosions, rain, fireworks and item pickups.
- **Builder Threads:** changes need a game restart. F3's `aB` rests at threads + 3 (5 in vanilla). F3+A must not hang or change the thread count.
- **Async Nearby Rebuilds:** `build near` leaves the profiler. Block changes in your own section may appear a frame or more late.
- **Fast Visibility Search:** F3's `C:` matches with the setting on and off from one spot. Look for holes in caves, underwater, above and below the world, in spectator mode inside blocks, after `/tp`, and after a render distance change.
- **Region Terrain Renderer:** the list in [RENDERER.md](RENDERER.md#verification).
- **Cached Fancy Clouds:** open the Artemis screen, which pauses single player, and compare F2 screenshots. Then rejoin, change render distance and press F3+T.
- **Fast Translucent Sorting:** nothing on screen should change. Look at water, stained glass and ice from many angles, and on 1.21.10 at translucent entities and items.

### HUD and text caching (1.8.9)

Both settings stay off by default until this passes.

- With each setting on and off, compare screenshots of the hotbar, chat, scoreboard, tab list, boss bar, title, action bar and nametags. Text must keep its colour, shadow and formatting, and `§k` must still scramble.
- With HUD Caching on, check translucent HUD backgrounds, item icons, pumpkin, portal, vignette and the crosshair's inverted colour. Mouse Strokes stays smooth.
- Resize the window, change GUI scale, open menus and the HUD editor, and press F3+T. Nothing should be stale, missing or doubled.
- Record FPS with both off, each on, and both on.

## Known limitations

- 1.8.9 can freeze on Save and Quit to Title. Vanilla stops the integrated server when the player disconnects, and if that finishes first, `IntegratedServer.initiateShutdown` waits for a task that never runs. It happened with and without the shared hook forms.
- Pylon in a Minecraft Launcher install has not been verified.
- 1.21.10 logs a session token only if Realms rejects it as malformed, because the server's error quotes it.
- The offline development user cannot join online-mode servers.
