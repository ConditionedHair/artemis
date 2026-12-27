# UI

Menus are trees of components, built once, that hold their own value, focus and scroll position. The engine follows the structure of [zabu](https://github.com/LynithDev/zabu): components with children, `layout`, `style`, `hoverStyles`, typed events and themes. It is new code written to that structure, not a copy of zabu's files. HUDs are not components, as in zabu: each draws itself onto a [`Canvas`](#canvas) every frame. Use components for anything interactive.

Artemis has its own splash, Modules, settings and HUD editor screens. Minecraft's own screens and controls are left as they are.

## Create a screen

```kotlin
class ExampleScreen : Screen() {
    private var volume = 50.0

    override fun init() {
        layout {
            align = Align.CENTER
            justify = Justify.CENTER
        }
        children(
            Block().configure {
                bounds.width = 220.0
                layout {
                    direction = Direction.VERTICAL
                    childWidth = ChildSize.FILL
                    gap = Gap(8.0)
                }
                style {
                    backgroundColor = colorScheme.surface
                    borderRadius = Theme.PANEL_RADIUS
                    padding = Padding(10.0)
                }
                children(
                    Label("Example"),
                    Slider(volume, 0.0..100.0).configure { onChange { volume = it } },
                    Button("Close").configure {
                        hoverStyles { backgroundColor = colorScheme.accent }
                        on<Clicked> { ScreenController.close(this@ExampleScreen) }
                    },
                )
            }
        )
    }
}
```

Open and close screens on the game thread with `ScreenController.show` and `close`. Only the frontmost input-capturing screen gets input. `Screen(false)` makes a non-interactive overlay. `usesMenuFont` picks the menu font instead of Minecraft's.

`init` runs once, before the first frame. A screen is itself a component, so it lays out its children and listens to events like any other. `ModCatalogScreen` is a full example, see [Modules screen](#modules-screen).

## Layout

| Setting in `layout { }` | Behaviour |
| --- | --- |
| `direction` | `HORIZONTAL` (the default), `VERTICAL`, or either one reversed |
| `align`, `justify` | Horizontal and vertical placement, whatever the direction. Each is `START`, `CENTER` or `END` |
| `gap` | Space between children. `Gap(both)` or `Gap(x, y)`, 0 by default |
| `childWidth`, `childHeight` | `FILL` stretches every child, or shares the space left along the direction |

- `Block()` flows its children. `Block(GridLayout(columns))` gives equal columns with measured row heights, and `Block(StackLayout())` overlaps children at their own `bounds`. `Scroll` is a clipped vertical viewport and needs a height.
- `fillWidth`, `fillHeight` and `fill()` stretch one child. `align` or `justify` does nothing once a child fills that direction.
- `bounds` is local to the parent. A zero width or height means "use the content's size".
- `position = Position.ABSOLUTE` in `style { }` takes a component out of the flow. `scale` affects drawing and input together.
- `offsetX`, `offsetY` and `opacity` are visual only, and hit-testing follows the offset.
- A component has one parent. Remove it before adding it elsewhere. Changing the tree while drawing is rejected.

## Styles and themes

`style { }` sets the base look and `hoverStyles { }` only what differs while hovered. `ComponentStyles` has `padding`, `backgroundColor`, `border`, `borderRadius`, `color`, `fontSize` and `position`. `ButtonStyles` and `FieldStyles` add to it, and `Theme` chooses the styles class and defaults for each component class.

## Events

| Event | Sent |
| --- | --- |
| `Pressed`, `Dragged`, `Released` | Primary button. The component that takes the press gets the drag and release |
| `Clicked` | A release over the component that took the press, or Enter or Space on a focused button |
| `CursorEnter`, `CursorExit` | The pointer entered or left the component or its children |
| `Scrolled`, `KeyPressed` | The wheel, under the pointer. Keys, to the focused component |
| `InputCancelled` | A press ended without a release, such as when the component was hidden |
| `Submitted` | Enter in a `TextField` |
| `Updated` | Every frame before layout, even while hidden, so hidden content can reappear |
| `Opened`, `Closed` | To the screen only |

- `on<Event> { }` listens and `once<Event> { }` listens one time.
- A press or wheel turn goes to the frontmost component, then up through its parents until one calls `consume()`. A listener for `Clicked` also takes the press.
- Tab moves focus through components with `focusable` set and scrolls them into view.
- Removing, hiding or disabling a component cancels its hover, focus and press.
- Put positioning that the layout cannot express in `Updated`. Do not rebuild the tree there every frame.

## Components

| Component | Value | Listen with |
| --- | --- | --- |
| `Button` | `text` or children. `primary()` fills it with the accent | `on<Clicked>` |
| `Toggle` | `checked` | `onChange` |
| `Slider` | `value` in a range | `onChange` |
| `Choice`, `Segmented` | Selected option | `onChange` |
| `TextField` | `value`, `placeholder` | `onChange`, `on<Submitted>` |
| `ColorField`, `Swatches` | `Color` | `onChange` |
| `Label`, `Paragraph`, `Icon`, `Glyph`, `ArtemisMark` | What to show | |
| `CustomWidget` | Drawn on a [`Canvas`](#canvas) by `onRender { }` | |

Setting a value in code never calls `onChange`, so refreshing a component from a model is safe.

To write a component, extend `Component` or `ComponentWithChildren` and override `intrinsicSize` and `render`. Drawing must not change the tree.

## Canvas

`Canvas` draws in local units: (0, 0) is the top left of the HUD or widget, and its scale is already applied. Nothing is kept between frames, so read values as you draw.

```kotlin
CustomWidget().configure {
    bounds = BoundingBox(width = 60.0, height = 20.0)
    onRender {
        rectangle(0.0, 0.0, 60.0, 20.0, if (hovered) colorScheme.hover else colorScheme.surface, 4.0)
        text("Example", 4.0, 4.0, colorScheme.text)
    }
}
```

| Call | Draws |
| --- | --- |
| `rectangle` | A filled rectangle, rounded when given a radius |
| `outline`, `roundedOutline` | A border |
| `text` | Text in a `Color`, or in a `ColorStyle` with its alpha and chroma. Returns the x where the text ends, so differently coloured parts can follow each other |
| `image`, `glyph`, `item`, `hotbar`, `discs` | An image by name or handle, a `GlyphShape`, an item, hotbar slots, and circles in one batch |
| `at(x, y) { }` | Everything inside, moved |

`textWidth` and `textHeight` measure in the font being drawn. A HUD draws the same way, see [ARCHITECTURE.md](ARCHITECTURE.md#add-a-mod).

## Settings rows

`SettingsContent` is one row and `SettingsSection` is a group of them. Both implement `createView(width)`. `Settings` builds both from titled declarations, and `SettingsGroup` hides rows by version and condition. The built-in controls bind directly to a typed `Setting` and write through it as the user changes it. Values are saved when the screen closes. See [ARCHITECTURE.md](ARCHITECTURE.md#add-a-mod).

Conditional rows keep their child and only change visibility, so hidden values are not overwritten. Editing a colour turns its chroma off.

## Design system

`ColorScheme` holds the Nocturne palette, read through `colorScheme`:

| Token | Colour | | Token | Colour |
| --- | --- | --- | --- | --- |
| Ink | `#0E0E12` | | Muted | `#9A97A8` |
| Surface | `#15151B` | | Moonlight (accent) | `#B9A8FF` |
| Raised | `#1C1C24` | | Violet | `#7B61FF` |
| Line | `#2A2A34` | | Moon (centre guides) | `#FF7AC6` |
| Text | `#EDEBF5` | | | |

`Theme` holds the radii: 10 for panels, 7 for cards and 5 for controls. The theme affects menus only, never saved HUD colours.

The Moonshot mark is drawn from triangles and discs by `MoonshotMark`, with a solid variant below 20 units. Menus draw text from a bundled sans-serif atlas (`ui.chrome` holds its metrics). Text with unsupported characters is drawn in Minecraft's font. HUDs use Minecraft's font. `design/icons/rasterize.sh` rebuilds `module-icons.png` and `hud-editor-actions.png` from their SVGs.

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

## Splash

`SplashAnimation` replaces Minecraft's loading screen on both versions. A version calls `report(progress)`, then `complete()`, and `draw(renderer, width, height)` each frame until `finished`. The 1280 × 720 scene scales to fit and stays centred, while the background and stars cover the whole window.

- **Loading:** a moon waxes with progress inside a thin ring. The shown value eases towards the reported one and never goes back. A stall moves it by at most one 100 ms step.
- **Ending:** it starts at the first frame drawn after `complete()`, so a stall between the two does not skip any of it.

| Time | Ending |
| --- | --- |
| 0 to 120 ms | The moon fills and pulses slightly. The ring widens and fades |
| 140 to 660 ms | The moon shrinks and travels to its place in the Moonshot mark. Its craters fade |
| From 200 ms | The mark and then the wordmark draw in |
| 1600 to 1900 ms | The whole scene fades to show the screen underneath |

- **Dismissing:** `dismiss()` fades the ending out over 160 ms, and never makes it longer. It does nothing before `complete()`.
- **Reduce motion:** the moon still waxes with progress. At `complete()` the finished mark and wordmark replace it at once and hold until the same fade. The stars do not twinkle and the ring does not widen.
- **Fade in:** a resource reload on 1.21.10 fades the scene in over 500 ms. The moon is two adjacent strips, lit and dark, so neither shows through the other while translucent. Craters overlap the dark side and appear only after that fade.

The crater colour, `#EA68B3`, is the only one that is not in `ColorScheme`.

## Modules screen

`ModCatalogScreen` holds the current filter and opens the other screens. The rest is in `ui.screen.catalog`:

| File | Owns |
| --- | --- |
| `CatalogFilter` | The chosen category and search text, and which modules match |
| `CatalogRail` | The logo, categories, Reduce motion and Edit HUD layout |
| `CatalogHeader` | The title, enabled count, search box and close button |
| `ModuleList` | The scrolling grid of cards and the "No modules match" message |
| `ModuleCard` | One module's card, with its toggle, settings link and animation |

## HUD editor

- The bottom dock has Modules, Snap, Grid, Reset and Done. Reset restores the position and scale of every unlocked module.
- Click a module to select it. Arrow keys nudge it by one unit, or one grid cell. Escape clears the selection, then closes the editor.
- **Grid** uses cells of 4 GUI units and is then the only snap target. **Snap** uses other modules' edges within 2 units and the screen centre within 3. Hold Shift to place freely. A resize ignores an edge that would take the scale outside 0.5 to 2.
- The toolbar under the selection opens settings, disables the module or locks it. A locked module cannot be moved, resized or reset, still blocks clicks, and still provides snap edges.
- Controls take clicks before dragging does, and overlapping modules are hit-tested front to back.

`HudEditorScreen` holds the selection, the current drag and the keyboard. The rest is in `ui.hud.editor`:

| File | Owns |
| --- | --- |
| `HudBox` | Where a HUD is on screen, and `moveTo`, which saves a position with its anchor |
| `HudDrag` | One move or resize, from grab to release |
| `HudSnapping` | Grid, edge and centre snapping for each axis, and the guides to draw |
| `HudEditorDock`, `HudEditorToolbar` | Their own buttons, placement and actions, on a shared `HudEditorPanel` |
| `HudEditorDrawing` | Grid, guides, outlines, handles and the name label |
