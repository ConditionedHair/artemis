# Retained UI

New screens use `ui.retained` and `ui.screen.RetainedScreen`. Elements are ordinary Kotlin objects, created once and retained until removed. Values, focus, pointer capture and scroll offsets live on those objects, not in qualified-name snapshots.

The existing `ui.element`, `ui.control` and frame-built `Screen` interface remain for legacy HUD drawing and settings declarations. They are a compatibility path, not the recommended interface for new menus. Built-in catalog and settings screens use the retained interface.

## Artemis design system

The catalogue, module settings and HUD editor chrome use the Nocturne palette in
`ui.retained.Theme`: Ink `#0E0E12`, Surface `#15151B`, Raised `#1C1C24`, Line
`#2A2A34`, Text `#EDEBF5`, Muted `#9A97A8`, Moonlight `#B9A8FF` (the accent),
Violet `#7B61FF` and Moon `#FF7AC6` (centre guides and the brand's moon). Role
tokens (`background`, `control`, `hover`, `selected`, `cardOn`, `accentInk`,
`guide`, `overlay`) and radii (panel 10, card 7, control 5) derive from them. The
theme affects UI chrome only, not saved HUD appearance, resource-pack fonts or
module colours. The design source is the "Artemis UI redesign" canvas.

The brand is the Moonshot mark: a two-tone arrowhead "A" (Moonlight and Violet
facets) aimed at a pink moon, with an orbit arc, drawn by `ui.render.MoonshotMark`
from triangles and discs rather than a bitmap. Below 20 units it draws a solid
16px variant. `drawWordmark` writes "artemis" with a pink moon for the dot of the
"i"; that dot is drawn only with the menu atlas, whose "i" geometry it knows.
`ArtemisMark` and `Wordmark` are retained elements; `replay()` restarts their
animation (1.4 s intro, 0.8 s when a menu opens via `MENU_TIME_SCALE`). Until
`replay()` they draw settled.

The built-in menu renderer uses a bundled sans-serif atlas. The redesign's
Inter and Space Grotesk are not loaded: the menus keep this atlas, with fake bold
for large wordmarks. Renderer selection is scoped to each built-in menu/editor
render and restored on failure. HUD overlays and legacy screens retain their
original renderer. Embedded legacy settings also build and draw with the original
renderer, preserving their font-dependent geometry. The private atlas uses smooth
filtering and does not initialise desktop fonts. Unsupported glyphs become `?`,
vanilla colour/reset codes remain supported, and decorative font styles have no
atlas variants.

Minecraft retains its own startup screen, main menu, settings
backgrounds and native controls.

## Motion

`ui.motion` drives every animation from `System.nanoTime`, so frame rate never
changes timing. `Animated` holds one value: `animateTo` interrupts any running
animation and continues from the current value, `play` restarts from an explicit
start, and `snapTo` jumps. Tokens are `MotionToken.QUICK` (140 ms), `STANDARD`
(220 ms), `SPRING` (240 ms, overshooting), `ENTER` (260 ms) and `EXIT` (160 ms),
each with its cubic-bezier easing in `Easings`. Lists stagger entrances by 24 ms
per item, capped at 12 items (`Motion.stagger`). `Motion.clock` is replaceable
for tests.

"Reduce motion" (the toggle at the foot of the Modules rail) is
`client.ClientPreferences.reduceMotion`, saved as `Interface` through
`ModSettingsStore` and applied to `Motion.reduced`. When set, movement, scale and
entrances jump to their targets. `Animated(essential = true)` values, used for
colour and hover fades, still animate.

Retained elements have visual-only `offsetX`/`offsetY` (hit-testing follows them)
and `opacity`, which `Scene` multiplies down the tree through
`ui.render.FadedRenderer`. Fully transparent subtrees are skipped. Faded text
below 2% alpha, and items below 50%, are not drawn. `GuiRenderer` gained an
alpha-aware `drawImage` and `drawTriangle`. 1.8.9 implements both natively;
other renderers fall back to opaque images at alpha ≥ 0.5 and triangles scanned
as thin rectangles.

## Built-in menus

`MenuScreen` is the shared 520 × 330 frame. It scales down with the viewport,
keeps an outer margin and dims the game behind it. Opening fades the panel in
while it scales from 97% and rises 5px (ENTER). Navigating between menus slides
the panel 14px (PUSH from the right, POP back from the left). Escape and Close
play the exit (EXIT) before closing.

The Modules screen has a category rail (All, HUD, Gameplay, Visual,
Performance, each with its count), the Reduce motion toggle and a primary "Edit
HUD layout" button that opens the HUD editor. Categories come from
`ModDescriptor.category`; `null` falls back to HUD for a `HudMod`, else Gameplay
(`Mod.resolvedCategory`). The header shows the category, "X of N enabled", search
and Close. Each card has an icon tile that turns Violet when enabled, its name
and category, an animated `Toggle`, the descriptor's one-line `description`, and a
Settings link. Cards lift on hover. Filtering by search or category keeps card
objects, resets the scroll position and replays the staggered entrance. When
nothing matches, an empty state is shown. Opening settings saves the catalogue
and closes it, while Back or Escape saves settings and reopens the same catalogue
instance, preserving its query, category and scroll position.

Module settings show Back, the module's icon, name and description, and Reset.
Reset restores declared defaults except `enabled`, `position`, `scale` and
`locked`, then replays the rows. Rows sit on grouped surfaces. Section headings
are small muted capitals. Choice settings with two to four options use
`Segmented` (a sliding indicator, Left/Right/A/D keys) when the options fit,
otherwise the cycling `Choice`. Colour settings show six preset `Swatches` and a
chip with the live colour that expands the full RGB, opacity and chroma editor.
Sliders show their value on the right (whole numbers for ranges of 10 or more)
and respond to Left/Right. HUD modules get a live preview pane that builds the
module's own preview content from its current settings over a sky and grass
backdrop. Changes apply immediately, while persistence remains tied to screen
exit.

In-game, check search and its empty state, category counts, back navigation,
Reset, segmented and swatch hit targets, the preview pane and Reduce motion at
different GUI scales.

## HUD editor

The HUD editor has no header card or instructional overlay, leaving the upper
viewport unobstructed. A bottom-centred dock (Modules, Snap, Grid, Reset, primary
Done) rises with a spring when the editor opens. Snap and Grid are toggles saved
in `ClientPreferences` (`hudSnap`, `hudGrid`). Reset restores every unlocked
module's default position and scale. Dock actions and padding consume primary
clicks, with Done closing through the normal save lifecycle. The dock and module
toolbar fit small viewports using the same geometry for painting and input.

Clicking a module selects it. The selection has a Moonlight outline, white
corner handles and a chip with its name and top-left position. Hovered modules
show a fainter outline and their handles. Escape clears the selection, then
closes the editor. The arrow keys nudge the selection by one GUI unit (one grid
cell with the grid on), kept on screen. With the grid on (cells of 4 GUI units,
8 pixels at GUI scale 2, drawn with every fourth line stronger), the grid is
the only snap target: a move puts whichever edge lies nearer a line onto it, and
a resize puts the dragged horizontal edge on a line (scale is uniform, so the
vertical edge follows). With the grid off and Snap on, moves snap to other
modules' edges within 2 units (Moonlight guides) and to the screen centre within 3
units (pink guides), and resizes to module edges. Holding Shift places freely.

The selected module has a compact toolbar centred below its outline. Its sliders
icon opens that module's settings, and Back or Escape returns to the same editor.
Trash disables the module and saves immediately, preserving its appearance and
position for re-enabling through Modules. The toolbar flips above at the bottom
edge and clamps to the viewport.

A third padlock button toggles `HudMod.locked`, saving immediately. Its grey
unlocked and lavender locked artwork are cells 2 and 3 of
`hud-editor-actions.png`, built with the other cells from
`design/icons/hud-editor-actions/*.svg` by `design/icons/rasterize.sh`, which also
rebuilds `module-icons.png`. The same setting appears as a shared "Locked" toggle
at the top of every HUD module's settings page. A locked module cannot be
dragged, resized, nudged or reset: it hides its resize handles, draws a muted
outline with a padlock badge and still absorbs body clicks, so modules beneath it
are not dragged. It remains selectable and still provides snapping edges.
Screen-fit clamping on viewport or GUI-scale changes still applies.

Primary clicks on these controls take priority over dragging and resizing.
Overlapping controls and module bodies are hit-tested frontmost-first, and
disabled modules no longer supply snapping edges.

## Create a screen

```kotlin
import com.github.conditioner.artemis.ui.retained.*
import com.github.conditioner.artemis.ui.screen.RetainedScreen
import com.github.conditioner.artemis.ui.screen.ScreenController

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
            textField(placeholder = "Search") { query ->
                println(query)
            }
            slider(value = volume, range = 0.0..100.0) { volume = it }
            button("Close") { ScreenController.close(this@ExampleScreen) }
        }
    }
}
```

Open and close screens on the game thread using `ScreenController.show(screen)` and `ScreenController.close(screen)`. Only the frontmost input-capturing screen receives input. `RetainedScreen(false)` is available for non-interactive overlays.

`buildContent` runs once on the first render. `updateContent(width, height)` is the place for viewport-dependent positioning. Element `onUpdate` callbacks run before measurement each frame, including for hidden elements, so conditional views can become visible again. Do not rebuild the whole tree there.

## Layout and ownership

- `box`: overlapping content or explicit positioning.
- `column` and `row`: flow layout with `gap` and `padding`. Rows vertically centre their children. Fixed-size columns distribute remaining height among `fillHeight` children, and rows do the same for `fillWidth`.
- `grid(columns = 4)`: equally spaced columns, measured row heights.
- `scroll`: clipped vertical viewport with automatic content bounds and scroll limits. Give it a viewport height and put a column or grid inside.

Coordinates and sizes are parent-local. A zero `width` or `height` requests intrinsic sizing. `measuredWidth` and `measuredHeight` expose the resulting layout size. `fillWidth` and `fillHeight` fill the allocated slot. `absolute = true` excludes an element from flow and uses its explicit coordinates. `scaleX` and `scaleY` transform drawing and input together, and must be positive. `left`, `top`, `right` and `bottom` are calculated world-space bounds.

```kotlin
root.scroll {
    width = 240.0
    height = 140.0
    column {
        fillWidth = true
        for (name in names) {
            button(name) { select(name) }
        }
    }
}
```

Builders return typed references:

```kotlin
val search = root.textField(placeholder = "Search")
search.value = "Artemis"
search.enabled = false
root.remove(search)
```

`Container.add(element)` returns the element. An element has exactly one owner. Remove it before attaching it elsewhere. Cycles and tree mutation during layout or drawing are rejected. Children are read-only snapshots, and parent assignment is internal. Removing, hiding or disabling an element cancels focus and pointer capture in its subtree.

Use `clipChildren = true` on ordinary containers when needed. Scroll clips by default. Nested clips intersect, and the parent clip is restored for subsequent siblings. The scene owns renderer scissor state during its render call.

## Values and interaction

| Control | Value | User callback |
| --- | --- | --- |
| `Button` | caption/custom children | `onClick` |
| `Toggle` | `checked: Boolean` | `onCheckedChange` |
| `Slider` | `value: Double`, explicit range | `onValueChange` |
| `Choice<T>` | selected option | `onValueChange` |
| `TextField` | `value: String`, separate placeholder | `onValueChange`, `onSubmit` |
| `KeyField` | `InputMapping?` | `onValueChange` |
| `ColorField` | `Color`, RGBA tracks | `onValueChange` |

Programmatic assignments update the control without firing its user callback. This makes model-to-view refresh safe:

```kotlin
root.toggle(checked = mod.enabled.value) {
    mod.enabled.value = it
}.apply {
    text = "Enabled"
    onUpdate = { checked = mod.enabled.value }
}
```

For builder functions, the final lambda is the user action/change callback. Appearance configuration is a named `configure` block, or an ordinary `.apply`:

```kotlin
root.button(
    "Save",
    configure = { width = 120.0 },
) {
    save()
}
```

A button is also a container. Compose custom content with `configure = { row { text("Save") } }`, leaving its caption empty. Controls do not inspect child names to discover behaviour.

The scene hit-tests frontmost-first, bubbles unhandled input through ancestors, focuses one element, and captures primary-button drags until release. Click activation requires a release inside the visible button. Keyboard focus supports forward Tab navigation and reveals focused controls inside scroll viewports. Enter/Space activate buttons. `onHoverChanged` and read-only `hovered` expose hover state. Disabled and hidden subtrees do not receive input.

For standalone use without Minecraft, construct `Scene(root)` and provide a `GuiRenderer`. Route `pointerMove`, `pointerDown`, `pointerDrag`, `pointerUp`, `keyTyped` and normalized `scroll` calls to it. Positive scroll deltas move upward. `cancelInput()` clears focus, hover and active capture. The game bridge normalizes raw wheel ticks and cancels interaction when a screen closes or another modal opens.

Current text editing supports typing and backspace, rather than a full selection/clipboard editor. Key capture accepts keyboard mappings, Escape cancels capture and Backspace clears the binding. Colour editing uses RGBA tracks rather than the legacy texture palette.

## Settings declarations

Existing declarations such as `BooleanSettingControl`, `SliderSettingControl` and `SettingsGroup` now implement `createView(mod, width)` and take the mod's typed `Setting` properties rather than keys. Built-in views are constructed once and immediately write through those settings in change callbacks. Integer-backed Boolean settings (`settings.booleanAsInt`) retain their original 0/1 representation. Choice controls read their labels from a `ChoiceSetting`, which translates between persisted indices and options. `ColorSettingControl` takes one `ColorStyle`. See [ARCHITECTURE.md](ARCHITECTURE.md#add-a-configurable-mod) for declaring settings.

Conditional controls keep their child object and update visibility without overwriting hidden values. Colour controls expand explicitly and bind colour, opacity and chroma independently. Editing a colour disables chroma.

`SettingsContent` and `SettingsSection` implementations can override `createView` to return any retained element. Default implementations use `LegacySettingsView`/`LegacySectionView`, which isolate old `buildContent` and ordered-array synchronisation. Existing legacy methods are retained for compatibility. The settings factory detects an external subclass that overrides only `buildContent` and routes it through the bridge instead of silently ignoring its custom UI. Override `createView` to opt into retained composition.

## Custom elements

Extend `Element` and override `intrinsicSize(renderer)` and `draw(renderer)`. Use the protected `rectangle` and `label` helpers for local-coordinate drawing, or use world geometry with the platform-neutral `GuiRenderer` directly. Drawing must not mutate the tree. Custom interactions can override pointer/key/scroll methods and return whether they handled an event.
