# HUD mods

Every HUD is off by default. Enable it in Modules, then move and resize it in the HUD editor (Right Shift). Several follow [EvergreenHUD](https://github.com/Polyfrost/EvergreenHUD) in behaviour and defaults. They are independent implementations, with no OneConfig or Compose dependency.

![HUD editor on 1.8.9, with the grid on and each HUD outlined](images/hud-editor.webp)

## Common behaviour

- **Size:** one scale factor, `scaledWidth / 450`, applies to both axes, so elements keep their proportions at any aspect ratio. Positions are relative to the screen.
- **Background:** black at alpha 128 with four-pixel corners by default. Radius 0 gives square corners.
- **Text HUDs** (FPS, CPS, Ping, Reach, Coordinates) size to their text plus four pixels on each side.
- **Previews:** the editor shows sample content without touching live data.
- **Upgrades:** new settings take their defaults and saved values are kept. To start one HUD afresh, close Minecraft and rename its file in `Artemis/settings/`. That also resets its position and enabled state.

## Armor (`ArmorDisplay`)

Shows armour and the main hand, helmet first. Offhand, shields and crossbows are excluded, and empty slots are skipped.

- **Style:** Custom uses Artemis's background. Vanilla uses the resource pack's hotbar strip, with text outside it. Long names beside each other can overlap.
- **Layout:** direction, order, spacing from 0 to 20 and individual slots.
- **Text:** none, durability, percentage (rounded up), name or inventory count, on any side. Durability text can blend between full and empty colours.
- **Counts:** bow arrow totals override held-item totals, which override the stack count. Turning decorations off hides them all.
- Items match by registry name, plus metadata for items with subtypes. Damage and custom names are ignored.

Settings from before `armorSchema` 1 are deliberately reset once, including position and enabled state.

## Coordinates (`Coordinates`)

- **Layout** is vertical or horizontal. X, Y, Z, Yaw and Pitch can each be hidden and coloured.
- **Dimension** converts X and Z between the Overworld and Nether by eight. Y and other dimensions are unchanged.
- **Decimal Places** runs from 0 to 3. Zero rounds to the nearest integer rather than to the block.
- **Show Direction** adds the sign you are facing on X and Z. A cardinal direction omits the other axis.

Position is the player's and rotation is the camera's, sampled each tick. The internal `gps` keys are kept for old files.

## CPS (`CPSDisplay`)

Counts presses of the bound Attack and Use actions over the last second, including keyboard bindings. Repeats and releases do not count. It works without Keystrokes enabled.

- **Button** picks Left, Right or Both, with a **CPS Button Divider** between them.
- **Hide After** hides the HUD after 0 to 30 seconds without a selected press. Zero keeps it visible.

## FPS (`FPSDisplay`)

**Format String** defaults to `#fps`:

| Token | Value |
| --- | --- |
| `#fps` | Minecraft's counter |
| `#avg`, `#med` or `#p50` | Average and median FPS |
| `#p95`, `#p99` | FPS of the 95th and 99th percentile frame times |
| `#low1`, `#low01` | FPS of the slowest 1% and 0.1% of frames |
| `#cst` | Consistency percentage |
| `#render`, `#overlay`, `#gui` | Milliseconds before the vanilla overlay, inside it, and in it plus everything after |
| `#calls` | GUI drawing calls in the last frame |

Use the **Value only** mode for a complete format, such as `#fps FPS | 1% #low1`.

- **Color By Value** goes from green at your usual FPS to red at half of it.
- **Minimum/Maximum Quality** and **Hide Above FPS** hide the HUD outside a range. The limit itself stays visible.
- Statistics cover the last second, and lows cover the last ten. Sampling continues while the HUD is hidden, so it can reappear. Percentiles interpolate, and samples expire by completion time.
- The usual FPS follows the average slowly, by 0.4% per update.

**Record Frame Phases (CSV)** appends one row a second to `.cache/perf`, or to `-Dartemis.perf.dir`. The marks behind it are always on and cost three `nanoTime` calls a frame. The three phases add up to the whole frame, and vsync wait falls in the first. A frame that misses a mark is dropped and counted in `FramePhases.discarded`, so a broken hook shows up as a rising count. `GuiDrawCalls` counts calls into the renderer, not GL calls.

## Inventory (`InventoryDisplay`)

- **Player** shows the three storage rows. **Ender Chest** shows the last contents you saw this session. The client cannot know what the server has not sent.
- Ender Chest contents are tracked even while the HUD is off, cleared on a world or server change, and never saved.
- **1.8.9** needs a real Ender Chest block and the expected 27-slot screen. Renamed chests and plugin menus do not count.
- **1.21.10** needs a 27-slot screen titled with `container.enderchest`. A plugin menu that reuses that key is tracked.
- **Style**, **Show Title**, **Slot Bounds** and **Item Decorations** set the look. Each Artemis screen starts its own depth layer, so items never cover menus.

## Keystrokes (`KeystrokesDisplay`)

![Keystrokes settings on 1.8.9, with row order, click counter and a live preview](images/module-settings.webp)

Follows your bindings, including keys rebound to mouse buttons, and stays live while a screen is open. Unbound keys show `NONE`.

- **Rows** can be hidden and reordered: Movement, Spacebar, Mouse, Sprint and Sneak.
- **Click Counter:** None, Small (subtitle), Large (replaces the name while clicking) or Only.
- **Show Each Jump** flashes on a real jump instead of staying lit while the key is held.
- **Per-Tick Updates** samples keys once a tick instead of every frame. CPS stays event-based.
- Background and text have separate fade times. The background defaults to 75 ms, and zero is immediate.

## Latency (`PingDisplay`)

Measures its own server-status round trip rather than the tab list's value, so it need not match gameplay latency.

- **Format** accepts `#ping`, `#avg` and `#high`, and defaults to `#pingms`.
- **Refresh** is 1 to 5 seconds after the last reply. There is one request at a time, with a five-second limit. DNS and connection time are excluded.
- Statistics reset on a new connection. A failed request keeps the last value.
- Single player shows 0 and can be hidden. Unknown shows -1. A server that blocks status requests stays unknown.
- Value colours run from green at 30 ms to red at 200 ms.

## Mouse Strokes (`MouseStrokesDisplay`)

- **Dot** follows movement. **Snake** leaves a fading trail lasting 100 to 3000 ms.
- **Raw Mouse Input** follows the mouse itself instead of the camera. Its units differ, so readjust sensitivity.
- Sensitivity, range, sizes and four colours are configurable.

Raw deltas are read after Minecraft takes them and are never consumed. Sampling resets in menus, on lost focus and after a world change. The trail is capped at 512 circles and drawn in one batch. The HUD is always drawn live, even with HUD Caching on.

## Potions (`PotionDisplay`)

- **Layout:** Full, Single Line or Stacked, vertical or horizontal, with alignment and spacing.
- **Sorting:** native, name, duration, amplifier, beneficial first or nonambient first, optionally reversed. Permanent effects sort last by duration.
- **Filters:** beneficial, harmful, ambient, nonambient, finite and permanent.
- **Names** accept `#effect`. Levels are Roman or Arabic. Blinking below a duration never changes the layout.

With no effects, the editor shows samples. They are drawn only and never applied to you.

## Reach (`ReachDisplay`)

Shows the distance to the point you hit on your last attack, to two decimals.

## Resource Pack (`ResourcePackDisplay`)

Shows a pack's icon, title and description, wrapped at 140 GUI pixels.

- **Ignore Overlay** (on by default) picks the lowest-priority pack that has textures. Off picks the highest. Packs without textures are skipped.
- With no such pack it shows Default and the vanilla icon.
- On 1.8.9, files are checked once a second and server packs come first. Reload resources after editing a pack's metadata.
