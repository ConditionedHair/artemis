# UI

Menus use retained elements: ordinary Kotlin objects, built once, that hold their own value, focus and scroll position. HUDs use the smaller frame-built `ui.element` tree instead, which is rebuilt as each frame is drawn. Use the retained elements for anything interactive.

## Create a screen

```kotlin
class ExampleScreen : RetainedScreen() {
    private var volume = 50.0

    override fun buildContent() {
        root.column {
            x = 20.0
            y = 20.0
            width = 220.0
            padding = 10.0
            gap = 8.0
            background = Theme.surface

            text("Example")
            slider(value = volume, range = 0.0..100.0) { volume = it }
            button("Close") { ScreenController.close(this@ExampleScreen) }
        }
    }
}
```

Open and close screens on the game thread with `ScreenController.show` and `close`. Only the frontmost input-capturing screen gets input. `RetainedScreen(false)` makes a non-interactive overlay.

`buildContent` runs once. Put viewport-dependent positioning in `updateContent(width, height)`. An element's `onUpdate` runs before measurement every frame, even while hidden, so conditional content can reappear. Do not rebuild the tree there.

## Layout

| Builder | Behaviour |
| --- | --- |
| `box` | Overlapping or explicitly placed content |
| `column`, `row` | Flow with `gap` and `padding`. `fillHeight` or `fillWidth` children share the space left |
| `grid(columns)` | Equal columns with measured row heights |
| `scroll` | A clipped vertical viewport. Give it a height |

- Coordinates are local to the parent. A zero `width` or `height` means "use the intrinsic size".
- `absolute = true` takes an element out of the flow. `scaleX` and `scaleY` affect drawing and input together.
- `offsetX`, `offsetY` and `opacity` are visual only, and hit-testing follows the offset.
- An element has one owner. Remove it before adding it elsewhere. Changing the tree during layout or drawing is rejected.
- Removing, hiding or disabling an element cancels focus and capture inside it.
- `clipChildren = true` clips an ordinary container. Nested clips intersect.

## Controls

| Control | Value | Callback |
| --- | --- | --- |
| `Button` | Caption or children | `onClick` |
| `Toggle` | `checked` | `onCheckedChange` |
| `Slider` | `value` in a range | `onValueChange` |
| `Choice`, `Segmented` | Selected option | `onValueChange` |
| `TextField` | `value`, `placeholder` | `onValueChange`, `onSubmit` |
| `ColorField`, `Swatches` | `Color` | `onValueChange` |

Setting a value in code never fires the callback, so refreshing a control from a model is safe. A builder's last lambda is the user's action, and appearance goes in `configure = { … }`.

`Scene` hit-tests front to back, passes unhandled input up through parents, and captures a primary drag until release. A click needs its release inside the button. Tab moves focus and scrolls it into view. Enter and Space press buttons. Text fields support typing and backspace only.

To write an element, extend `Element` and override `intrinsicSize` and `draw`. Drawing must not change the tree.

## Settings rows

`SettingsContent` is one row and `SettingsSection` is a group of them. Both implement `createView(width)`. The built-in controls bind directly to a typed `Setting` and write through it as the user changes it. Values are saved when the screen closes. See [ARCHITECTURE.md](ARCHITECTURE.md#add-a-mod).

Conditional rows keep their child and only change visibility, so hidden values are not overwritten. Editing a colour turns its chroma off.

## Design system

`Theme` holds the Nocturne palette:

| Token | Colour | | Token | Colour |
| --- | --- | --- | --- | --- |
| Ink | `#0E0E12` | | Muted | `#9A97A8` |
| Surface | `#15151B` | | Moonlight (accent) | `#B9A8FF` |
| Raised | `#1C1C24` | | Violet | `#7B61FF` |
| Line | `#2A2A34` | | Moon (centre guides) | `#FF7AC6` |
| Text | `#EDEBF5` | | | |

Radii are 10 for panels, 7 for cards and 5 for controls. The theme affects menus only, never saved HUD colours. Minecraft's own screens stay native.

The Moonshot mark is drawn from triangles and discs by `MoonshotMark`, with a solid variant below 20 units. Menus draw text from a bundled sans-serif atlas (`ui.chrome` holds its metrics). Unsupported glyphs become `?`. HUDs use Minecraft's font. `design/icons/rasterize.sh` rebuilds `module-icons.png` and `hud-editor-actions.png` from their SVGs.

## Motion

Animations read `System.nanoTime`, so frame rate does not change their timing. `Animated.animateTo` continues from the current value, `play` restarts, and `snapTo` jumps.

| Token | Duration |
| --- | --- |
| `QUICK` | 140 ms |
| `STANDARD` | 220 ms |
| `SPRING` | 240 ms, overshoots |
| `ENTER` | 260 ms |
| `EXIT` | 160 ms |

Lists stagger by 24 ms per item, up to 12 items. **Reduce motion** makes movement, scale and entrances jump to their targets. Values marked `essential`, such as hover fades, still animate.

`FadedRenderer` applies opacity down the tree. Text below 2% and items below 50% opacity are not drawn.

## Menus

`MenuScreen` is the shared 520 × 330 frame, scaled down to fit small viewports.

- **Modules:** a category rail with counts, search, Reduce motion, and Edit HUD layout. Categories come from `ModDescriptor.category`. Without one, a `HudMod` is listed under HUD and anything else under Gameplay. Going into settings and back keeps the search, category and scroll position.
- **Module settings:** Reset restores defaults except `enabled`, `position`, `scale` and `locked`. A choice with two to four options is `Segmented` when it fits, otherwise `Choice`. HUD mods show a live preview.

## HUD editor

- The bottom dock has Modules, Snap, Grid, Reset and Done. Reset restores the position and scale of every unlocked module.
- Click a module to select it. Arrow keys nudge it by one unit, or one grid cell. Escape clears the selection, then closes the editor.
- **Grid** uses cells of 4 GUI units and is then the only snap target. **Snap** uses other modules' edges within 2 units and the screen centre within 3. Hold Shift to place freely. A resize ignores an edge that would take the scale outside 0.5 to 2.
- The toolbar under the selection opens settings, disables the module or locks it. A locked module cannot be moved, resized or reset, still blocks clicks, and still provides snap edges.
- Controls take clicks before dragging does, and overlapping modules are hit-tested front to back.
