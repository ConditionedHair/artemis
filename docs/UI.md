# Retained UI

New screens use `ui.retained` and `ui.screen.RetainedScreen`. Elements are ordinary Kotlin objects, created once and retained until removed. Values, focus, pointer capture and scroll offsets live on those objects, not in qualified-name snapshots.

The existing `ui.element`, `ui.control` and frame-built `Screen` interface remain for HUD drawing and external declarations. They are a compatibility path, not the recommended interface for new menus. Built-in catalog and settings screens use the retained interface.

## Artemis design system

The catalogue, module settings and HUD editor chrome share the startup splash's
charcoal `#151617`, warm off-white `#edece8`, muted `#92938f` and lavender
`#afa9ec`. `ui.retained.Theme` owns surface, border, interaction, spacing and
radius tokens. Menus use fine borders, drawn-bow branding and a short eased
entrance instead of a zoom from zero size. This theme affects UI chrome, not
saved HUD appearance, resource-pack fonts or module colours.

The built-in menu renderer uses the splash's bundled sans-serif atlas. Renderer
selection is scoped to each built-in menu/editor render and restored on failure.
HUD overlays and external screens retain their original renderer. Embedded
legacy settings also build and draw with the original renderer, preserving their
font-dependent geometry. The private atlas uses smooth filtering and does not
initialise desktop fonts. Unsupported glyphs become `?`, vanilla colour/reset
codes remain supported, and decorative font styles have no atlas variants.

## Minecraft main menu and native buttons

The Minecraft main menu uses the same charcoal background, drawn-bow mark,
warm-white title and lavender-accented controls as the splash and module menus.
Its asymmetric composition pairs an oversized bow, angular trajectory marks
and a faint survey grid with a separate native play panel and compact,
right-aligned Options, Language and Quit icons. Utility captions appear only
on hover, and the icon controls retain their native IDs and actions. Geometry scales with the viewport, including actual native hit boxes.
Minecraft continues to own button actions and navigation, including demo-mode
actions and graphics warnings.

Standard Minecraft buttons use the shared surfaces, fine rounded borders,
hover accent and disabled colours. ASCII captions use the bundled menu font,
while localised captions with unsupported characters retain Minecraft's font.
Native option, volume and page sliders, plus OptiFine option/shader sliders,
use lavender tracks and moving thumbs. Native press/drag/release, value ranges,
snapping and callbacks remain responsible for changes. Super Secret Settings
and skin-option buttons share the standard skin without replacing their actions.

The out-of-world settings background uses a matching charcoal gradient rather
than dirt, while in-world dimming remains unchanged. Unknown third-party
controls retain their own painting rather than losing custom behaviour.

## Built-in menus

The catalogue uses bordered three-column cards with live enabled/disabled labels, independent settings buttons and lavender on/off switches. A result count follows the search query. Search filters names case-insensitively, trims whitespace and displays an empty state. Filtering retains card objects and resets the scroll position. Opening settings saves the catalogue and closes it, while Back or Escape saves settings and reopens the same catalogue instance, preserving its query and scroll position. Directly opened settings still close normally.

The shared 480 × 340 logical frame scales down with the viewport and keeps an outer margin. Settings use padded, aligned rows with compact right-aligned controls, and colour rows expand through Edit/Done. Overflowing content has a scroll-position indicator and supports wheel scrolling and keyboard focus reveal. Changes apply immediately, while persistence remains tied to screen exit.

`MenuLayoutTest` exercises card containment, search/empty states, return navigation, settings alignment/colour expansion, graphical switch input and scaled hit targets without a native game window.

## HUD editor

The HUD editor has no header card or instructional overlay, leaving the upper viewport unobstructed. A bottom-centred Modules/Done dock provides navigation. Dock actions and padding consume primary clicks, with Done closing through the normal save lifecycle. The dock and module toolbars fit small viewports using the same geometry for painting and input. Lavender outlines, resize handles and snap guides leave actual HUD content untinted.

Each enabled HUD module has a compact, shared dark toolbar centred below its editor outline, including modules with empty content. Small 9px sliders and muted-red trash outline icons sit in 12px hit targets without individual button borders. The sliders icon opens that module's settings, while Back or Escape saves settings and returns to the same editor. Trash disables the module and saves immediately, preserving its appearance and position for re-enabling through Modules. The toolbar flips above at the bottom edge and clamps to the viewport.

Primary clicks on these controls take priority over dragging and resizing. Overlapping controls and module bodies are hit-tested frontmost-first, and disabled modules no longer supply snapping edges. Geometry, removal, rendering and return-navigation tests run without a native game window. The prior crescent-branded catalogue, settings and editor were also visually checked in an actual local OptiFine client. This is not exhaustive input or gameplay compatibility coverage.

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
root.toggle(checked = settings.getBoolean("enabled")) {
    settings["enabled"] = it
}.apply {
    text = "Enabled"
    onUpdate = { checked = settings.getBoolean("enabled") }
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

Existing declarations such as `BooleanSettingControl`, `SliderSettingControl` and `SettingsGroup` now implement `createView(mod, width)`. Built-in views are constructed once and immediately write typed values to `mod.settings` in change callbacks. Integer-backed Boolean settings retain their original 0/1 representation. Choice controls translate between persisted indices and displayed options.

Conditional controls keep their child object and update visibility without overwriting hidden values. Colour controls expand explicitly and bind colour, opacity and chroma independently. Editing a colour disables chroma.

External `SettingsContent` and `SettingsSection` implementations can override `createView` to return any retained element. Default implementations use `LegacySettingsView`/`LegacySectionView`, which isolate old `buildContent` and ordered-array synchronisation. Existing legacy methods are retained for compatibility. The settings factory detects an external subclass that overrides only `buildContent` and routes it through the bridge instead of silently ignoring its custom UI. Override `createView` to opt into retained composition.

## Custom elements

Extend `Element` and override `intrinsicSize(renderer)` and `draw(renderer)`. Use the protected `rectangle` and `label` helpers for local-coordinate drawing, or use world geometry with the platform-neutral `GuiRenderer` directly. Drawing must not mutate the tree. Custom interactions can override pointer/key/scroll methods and return whether they handled an event.
