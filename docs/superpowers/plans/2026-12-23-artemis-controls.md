# Artemis Controls, Stage 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Draw Minecraft's buttons, switches, cycles, sliders, checkboxes, keybinds and text fields in the Artemis style on 1.8.9 and 1.21.10.

**Architecture:** `core` owns every shape and animation in `ui.control`. Each version hooks the widget's draw method, describes the widget as a `Control`, and hands it to `ControlPainter`. Minecraft still owns layout, input, focus, tooltips and narration.

**Tech Stack:** Kotlin, ASM through Artemis's `InjectionEngine`, LWJGL 2 on 1.8.9, `GuiGraphics` on 1.21.10.

**Spec:** [2026-12-23-artemis-controls-design.md](../specs/2026-12-23-artemis-controls-design.md). Visual reference: the Buttons, Values, Keybinds, Pause menu, Video settings and Controls artboards linked there.

## Global Constraints

- No comments in code of any kind. Rationale goes in `docs/`.
- No commits, pushes or tags unless Bryan asks in that message. Tasks end at a checkpoint, not a commit.
- No unit tests. Verify with the build, `patchedClient` and native runs.
- `ModRegistry.kt` has Bryan's uncommitted edit. Do not touch it.
- `core` compiles without Minecraft or LWJGL and never branches on the version.
- Injector callbacks are `@JvmStatic` and use only `Any` and primitives. Edits are named `patch<Method>`, are idempotent and assert the shape they expect. A new branch target needs its own frame.
- Colours come from `Theme`. The only new ones are `danger #FF8B85`, `dangerFill #1F161B` and `dangerBorder #5A2E36`.
- Container screens keep Minecraft's drawing in this stage.
- A failure logs once with `[Artemis]`, turns the style off for the session, and Minecraft draws that control.
- Evidence goes in `.cache/controls/`. Long build output goes to a log there.

`CORE` is `core/src/main/kotlin/com/github/conditioner/artemis`. `V189` and `V12110` are each version's `src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` or `minecraft12110`.

## Review Focus

1. **The game is in another language:** labels stay readable, never `?`, and "name: value" still splits. (Tasks 1, 2 and 4)
2. **A slider is dragged on 1.8.9:** the value still changes. `mouseDragged` both updates the value and draws the knob, so skipping the method would freeze every slider. (Task 2)
3. **A styled button sits in a scrolled list on 1.21.10:** its corners do not spill past the list edge. `TriangleRenderState` only knows Artemis's own scissor today. (Task 4)
4. **A villager, beacon or other container screen is open:** its controls look exactly as before. (Tasks 2 and 4)
5. **A label is wider than its button:** it shrinks, then ends in `...`. It never overlaps the value. (Task 1)

## Files

| File | Responsibility |
| --- | --- |
| Create `CORE/ui/control/Control.kt` | `Control`, `ControlBox`, `ControlRole`, `KeycapState`, `ControlText` |
| Create `CORE/ui/control/ControlPainter.kt` | All drawing and per-widget animation |
| Create `CORE/ui/control/ControlStyle.kt` | On/off state and failure handling |
| Modify `CORE/ui/retained/Element.kt`, `Glyph.kt` | Danger colours; `GLOBE`, `PERSON`, `LOCK`, `UNLOCK` and `CHECK` glyphs |
| Modify `CORE/client/ClientPreferences.kt`, `CORE/ui/screen/ModCatalogScreen.kt` | Styled menus preference and its switch |
| Modify `V189/Minecraft189MenuFont.kt` | Fall back to Minecraft's font |
| Create `V189/Minecraft189Controls.kt`, `V12110/Minecraft12110Controls.kt` | Describe native widgets as `Control` |
| Create `V189/injector/GuiButtonInjector.kt`, `GuiOptionSliderInjector.kt`, `GuiSliderInjector.kt`, `SoundSliderInjector.kt`, `GuiButtonLanguageInjector.kt`, `GuiLockIconButtonInjector.kt`, `GuiTextFieldInjector.kt`, `KeyEntryInjector.kt`, `GuiControlsInjector.kt`, `GuiIngameMenuInjector.kt` | 1.8.9 hooks |
| Create `V12110/injector/AbstractButtonInjector.kt`, `AbstractSliderButtonInjector.kt`, `CheckboxInjector.kt`, `CenteredIconInjector.kt`, `LockIconButtonInjector.kt`, `EditBoxInjector.kt`, `KeyEntryInjector.kt`, `PauseScreenInjector.kt` | 1.21.10 hooks |
| Modify `V12110/Minecraft12110Renderer.kt`, `Minecraft12110Platform.kt` | Respect Minecraft's own scissor; draw from a `GuiGraphics` alone |
| Modify both `Injectors.kt`, `versions/1.21.10/src/main/resources/mappings/12110-hooks.srg` | Registration and names |
| Modify `docs/UI.md`, `MULTIVERSION.md`, `ARCHITECTURE.md`, `VALIDATION.md` | Documentation |

---

### Task 1: The controls in core

**Files:** every `CORE` file above, and `V189/Minecraft189MenuFont.kt`.

**Interfaces, produced:**

```kotlin
data class ControlBox(val x: Double, val y: Double, val width: Double, val height: Double,
	val hovered: Boolean, val focused: Boolean, val pressed: Boolean, val enabled: Boolean, val opacity: Double = 1.0)

enum class ControlRole { STANDARD, PRIMARY, DANGER; companion object { fun of(translationKey: String): ControlRole } }
enum class KeycapState { BOUND, LISTENING, CONFLICT, UNBOUND;
	companion object { fun of(listening: Boolean, unbound: Boolean, conflict: Boolean): KeycapState } }

sealed interface Control {
	class Push(val label: String, val role: ControlRole = ControlRole.STANDARD, val trailingInset: Double = 0.0) : Control
	class Icon(val shape: GlyphShape, val lit: Boolean = false) : Control
	class Switch(val label: String, val on: Boolean) : Control
	class Cycle(val label: String, val value: String, val index: Int, val count: Int) : Control
	class Slider(val label: String, val value: String, val ratio: Double, val steps: Int, val dragging: Boolean) : Control
	class Keycap(val label: String, val state: KeycapState) : Control
	class Check(val checked: Boolean) : Control
	object Field : Control
}

object ControlText { fun split(text: String, name: String? = null): Pair<String, String> }

object ControlPainter {
	fun draw(renderer: GuiRenderer, widget: Any, box: ControlBox, control: Control)
	fun tooltip(renderer: GuiRenderer, text: String, x: Double, y: Double, screenWidth: Double, screenHeight: Double)
}

object ControlStyle {
	val active: Boolean
	fun attempt(draw: () -> Unit): Boolean
}
```

- [ ] **Step 1: Add the colours and glyphs.** Draw the five glyphs with `Glyphs.line` and `arc` on the existing 16-unit grid, copying the `globe`, `person`, `lock`, `unlock` and `check` icons on the canvas.

- [ ] **Step 2: Write `ControlText.split`.** With a `name` that starts the text, the value is the rest with leading spaces and `:` or `：` removed. Without one, split at the first `:` or `：` and trim both sides. With no colon, return the whole text and an empty value. Expected: `("VSync: ON", "VSync")` gives `VSync`, `ON`. `("Volume : 80%", null)` gives `Volume`, `80%`. `("Reset", null)` gives `Reset` and nothing.

- [ ] **Step 3: Write `ControlRole.of` and `KeycapState.of`.** `gui.done` and `menu.returnToGame` are PRIMARY. `selectWorld.delete`, `selectWorld.deleteButton`, `selectServer.delete` and `selectServer.deleteButton` are DANGER. Everything else is STANDARD.

  Write `KeycapState.of` here too. The first true argument wins, in the order listening, unbound, conflict. With none true it is BOUND. Adapters only supply the three facts and never order them.

- [ ] **Step 4: Write `ControlPainter`.** All sizes are GUI units:

| Part | Values |
| --- | --- |
| Surface | radius `Theme.CONTROL_RADIUS`, border `Theme.STROKE`; idle `control`/`border`, hover `hover`/`#463E72`, disabled `surface`/`#22222B` with text `#8A8798` |
| Focus | 1-unit `accent` ring, 1 unit outside the box |
| Push | label scale 0.8, centred, 1 unit lower while pressed. Primary: `accent` fill, `#D6CCFF` on hover, `accentInk` text. Danger: `dangerFill`/`dangerBorder` with `danger` text, inverted on hover with `#2B1113` text |
| Switch, Cycle, Slider | label scale 0.75, 7 from the left. Value in `accent`, 7 from the right |
| Switch | track 23 × 12, `disabled` to `violet`. Moon 9 across, 1.5 inset, 11 travel. Off is a crescent, on is full in `text` with three `#CFC6F5` craters |
| Cycle | one mark per option, 1.5 high, 2 apart, 2.5 above the bottom edge. Text sits 1.5 higher |
| Slider | track 1.5 high, 3.5 above the bottom. Grip 5 across, `accent`, `moon` while dragging. A notch per step when `steps` is 1 to 10 |
| Keycap | a push surface with a 2-unit lower lip in `disabled`. Listening: fill `#2A1723`, border, lip and text `moon`, label "Press a key" and a pulsing moon. Conflict: `dangerFill`, border and lip `#8E3440`, `danger` text. Unbound: `ink` fill, no lip, `muted` "Not bound" |
| Check | 12-unit box at the left, radius 3.5. Checked fills with `accent` and a `CHECK` glyph in `accentInk` |
| Field | `ink` fill, `border` edge, `accent` edge when focused |

  Rules the table does not settle:
  - **Unbound edge:** solid, not dashed, because the renderer has no dashed line.
  - **Fit:** a label too wide for its space shrinks to 75% of its scale, then uses the existing `fitText` in `ui/retained/Controls.kt`. In a value cell only the name shrinks or shortens, leaving 6 units before the value.
  - **Animation:** a `WeakHashMap` from widget to its `Animated` values: hover (`QUICK`, essential), switch (`SPRING`), grip (`QUICK`). A new entry starts at the current state, so opening a screen plays nothing.
  - **Renderer:** draw through `FadedRenderer(renderer.menuRenderer)` with `alpha = box.opacity`.
  - **Tooltip:** `ink` fill, `#463E72` border, 7 padding, text scale 0.7, 6 units right of and below the pointer, kept on screen.

- [ ] **Step 5: Write `ControlStyle`.** `active` is true while the preference is on and nothing has failed. `attempt` returns false without drawing when inactive. If `draw` throws, it logs `[Artemis] Styled menus turned off: <failure>` once, deactivates for the session and returns false.

- [ ] **Step 6: Add the preference.** `styledMenus`, a boolean defaulting to true, with a "Styled menus" switch above Reduce motion in the module rail at `PANEL_HEIGHT - 80`, using the same label and `Toggle` sizes.

- [ ] **Step 7: Fix the 1.8.9 menu font.** When `MenuFontMetrics.supports(text)` is false, `stringWidth` and `drawString` use `Minecraft189FontRenderer`, with `y` moved down by `1.5 * scaleY` to centre the shorter font. 1.21.10 already chooses this way. Add the same offset there.

- [ ] **Step 8: Verify.** Run `./gradlew formatKotlin build > .cache/controls/core.log 2>&1`, then `grep -E 'BUILD|^e: ' .cache/controls/core.log`. Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 9: Compare with the canvas.** From a throwaway main class in `.cache/controls/`, draw every control in every state through a Java2D `GuiRenderer`, with `Motion.clock` replaced so animations have finished. Include a 60-unit wide button labelled "Resource pack settings" and a 100-unit cell with a long name. Expected: they match the canvas, the long labels shorten, and no name touches its value.

### Task 2: Buttons, switches, cycles and sliders on 1.8.9

**Files:** `V189/Minecraft189Controls.kt`; the `GuiButton`, `GuiOptionSlider`, `GuiSlider`, `SoundSlider`, `GuiButtonLanguage` and `GuiLockIconButton` injectors; `Injectors.kt`.

**Interfaces:**
- Consumes: Task 1.
- Produces: `Minecraft189Controls.styled(): Boolean`, `drawButton(button: GuiButton): Boolean`, `drawIcon(button: GuiButton, mouseX: Int, mouseY: Int): Boolean`.

- [ ] **Step 1: Hook `GuiButton.drawButton`.** Straight after the only `PUTFIELD hovered`, insert: call `styled()Z`; if true, invoke the widget's own `mouseDragged(minecraft, mouseX, mouseY)`, then `drawButton(Object)Z`, and return if that is true. Both skip targets are the same new label with an `F_SAME` frame. Check that the frame before this point already lists the `FontRenderer` local.

- [ ] **Step 2: Suppress the vanilla slider knobs.** In `mouseDragged` of `GuiOptionSlider`, `GuiSlider` and `GuiScreenOptionsSounds$Button`, the drag branch ends at the label its `IFEQ` jumps to. After that label and its frame, insert `if (styled()) return`. Everything before it, which updates the value, stays. Assert exactly two `drawTexturedModalRect` calls follow.

  If `drawButton` then fails, that one frame has no knob. The next frame is fully vanilla.

- [ ] **Step 3: Describe the widgets.** `styled()` is `ControlStyle.active` and the current screen is not a `GuiContainer`.

| Widget | Control |
| --- | --- |
| `GuiOptionButton` with `getEnumBoolean()` | `Switch`, `on` from `GameSettings.getOptionOrdinalValue` |
| `GuiOptionButton` for `RENDER_CLOUDS`, `AMBIENT_OCCLUSION`, `PARTICLES`, `CHAT_VISIBILITY` (3), `GUI_SCALE` (4), `GRAPHICS` (2) | `Cycle` with the index from its `GameSettings` field |
| Any other `GuiOptionButton` | `Push` with the whole text |
| `GuiListButton` | `Switch` from `field_175216_o` |
| `GuiCustomizeSkin$ButtonPart` | `Switch` from `isWearing` for its part |
| `GuiOptionSlider`, `GuiSlider`, sound slider | `Slider` from `sliderValue`, `sliderPosition`, `field_146156_o`; dragging from `dragging`, `isMouseDown`, `field_146155_p`. `steps` is 4 for `MIPMAP_LEVELS`, otherwise 0 |
| Any other `GuiButton` | `Push`. Its role comes from comparing `displayString` with `I18n.format` of each key in `ControlRole` |

  Names come from `I18n.format(option.enumString)`. Read private fields through cached reflection with `RuntimeMappings.field`, as `Minecraft189TextMeshCache` does. `pressed` is `hovered` with the left button held. `focused` is always false, because 1.8.9 has no keyboard focus for buttons.

- [ ] **Step 4: Hook the icon buttons.** At HEAD of `drawButton` in `GuiButtonLanguage` and `GuiLockIconButton`, return if `drawIcon` handled it. It draws nothing and returns true when the button is not visible. Shapes: `GLOBE`, and `LOCK` lit or `UNLOCK` from `field_175231_o`.

- [ ] **Step 5: Build and run.** `./gradlew formatKotlin build > .cache/controls/v189.log 2>&1`. Expected: `BUILD SUCCESSFUL`. Then `javap -c` each patched class and confirm that `mouseDragged` is still invoked and each callback appears once.

- [ ] **Step 6: Check in game.** On Java 8 vanilla, screenshot the title, pause, options, video, sound, skin and world customisation screens into `.cache/controls/189/`. Expected:
  - FOV, sensitivity, mipmap and volume change while dragging, and keep the value after reopening.
  - A switch and a cycle change on click, with sound.
  - A villager and a beacon screen match a screenshot taken with Styled menus off.
  - With the language set to 日本語 and then Français, labels are readable and values split.
  - Turning Styled menus off restores Minecraft's drawing without a restart.

### Task 3: Keybinds and text fields on 1.8.9

**Files:** the `KeyEntry`, `GuiControls` and `GuiTextField` injectors; `Minecraft189Controls.kt`; `Injectors.kt`.

**Interfaces, produced:** `drawKeycap(button: Any, key: Any, minecraft: Any, mouseX: Int, mouseY: Int)`, `drawPendingTooltip(mouseX: Int, mouseY: Int)`, `drawFieldWell(field: Any): Boolean`.

- [ ] **Step 1: Hook `GuiKeyBindingList$KeyEntry.drawEntry`.** Assert two `GuiButton.drawButton` calls. Replace the second, which draws the key, by loading the entry's `keybinding` field before the arguments' callback. The callback marks the button as a keycap, calls `button.drawButton`, then clears the mark in `finally`. `drawButton` in Task 2 checks the mark first.

- [ ] **Step 2: Supply the key's facts.** Pass three facts to `KeycapState.of`. `listening` is `(currentScreen as GuiControls).buttonId === key`. `unbound` is a key code of 0. `conflict` is another entry in `gameSettings.keyBindings` with the same code. The label is `GameSettings.getKeyDisplayString(code)`, never the vanilla text with its `> <` and colour codes.

- [ ] **Step 3: Name the conflict.** While a conflicting key is hovered, remember "Also <the first other action's translated name>". Before `RETURN` in `GuiControls.drawScreen`, draw it with `ControlPainter.tooltip` and forget it.

- [ ] **Step 4: Hook `GuiTextField.drawTextBox`.** After the `IFEQ` that follows `getEnableBackgroundDrawing`, call `drawFieldWell` and jump to that same `IFEQ` target when it returns true. It returns false when `styled()` is false. The label and its frame already exist. The well covers the vanilla outline: 1 unit outside the field on every side. Text, caret and selection stay vanilla.

- [ ] **Step 5: Build and check in game.** Same build command, log `v189-keys.log`. Expected: rebinding works for a key, a mouse button and Escape, which unbinds. Two actions on Q both turn red and name each other. Reset is unavailable until a key changes. Typing, selecting and clicking inside the world name and server address fields work. Chat and creative search, which have no background, are unchanged.

### Task 4: Buttons, switches, cycles, sliders and checkboxes on 1.21.10

**Files:** `V12110/Minecraft12110Controls.kt`; the `AbstractButton`, `AbstractSliderButton`, `Checkbox`, `CenteredIcon` and `LockIconButton` injectors; `Minecraft12110Renderer.kt`, `Minecraft12110Platform.kt`; `Injectors.kt`; `12110-hooks.srg`.

**Interfaces:**
- Consumes: Task 1.
- Produces: `Minecraft12110Platform.render(graphics: GuiGraphics, action: () -> Unit)`, `Minecraft12110Controls.drawButton(widget: Any, graphics: Any): Boolean`, `drawSlider(widget: Any, graphics: Any): Boolean`, `drawIcon(widget: Any, graphics: Any): Boolean`.

- [ ] **Step 1: Add the names.** For each target class, method, and private field read below, add `CL`, `MD` or `FD` lines to `12110-hooks.srg` from the official mappings the 1.21.10 build downloads.

- [ ] **Step 2: Draw from a widget.** The new `render` overload reads `GuiGraphics.guiRenderState` by cached reflection. `Frame` also keeps `graphics.scissorStack.peek()` as the outer scissor. `drawTriangle` passes the Artemis scissor when set, already intersected with the outer one, and otherwise the outer one. `GuiGraphics.enableScissor` intersects by itself.

- [ ] **Step 3: Hook at HEAD.** In `renderWidget` of `AbstractButton` and `AbstractSliderButton`, return when the callback returns true. The new label gets an `F_SAME` frame. Because that skips vanilla's tail, the callback repeats it when hovered: `requestCursor` with `POINTING_HAND` if active, otherwise `NOT_ALLOWED`. For a slider it is `RESIZE_EW` while dragging and `POINTING_HAND` otherwise. Compare these with the bytecode before writing them.

  `OptionInstanceSliderButton` calls super first, so its delayed apply still runs.

- [ ] **Step 4: Describe the widgets.** Return false when the current screen is an `AbstractContainerScreen`.

| Widget | Control |
| --- | --- |
| `CycleButton` with a Boolean value and `displayOnlyValue` false | `Switch`, label from `name` |
| Other `CycleButton` with `displayOnlyValue` false | `Cycle`, `index`, and `count` from `values.getSelectedList()`. Above 8 options, `count` is 0 and no marks are drawn |
| `CycleButton` with `displayOnlyValue` true | `Push` |
| `AbstractSliderButton` | `Slider` from `value` and `dragging`. For an `OptionInstanceSliderButton` whose values are an `IntRangeBase`, `steps` is `maxInclusive - minInclusive`, otherwise 0 |
| `SpriteIconButton$CenteredIcon` | `Push` with an empty label. Its icon follows in Step 5 |
| `SpriteIconButton$TextAndIcon` | `Push` with `trailingInset` = sprite width + 4. Vanilla draws the icon |
| Any other `AbstractButton` | `Push`, role from its message's translation key |

  `box.opacity` is the widget's `alpha`, so the title screen fade still works. A message with its own colour, bold or italic style is drawn by vanilla's `renderString` over an unlabelled `Push`.

- [ ] **Step 5: Hook the icons.** After `CenteredIcon`'s `super.renderWidget`, return if `drawIcon` handled it. It handles the sprites `icon/language` and `icon/accessibility` with `GLOBE` and `PERSON`, and leaves any other sprite to vanilla. At HEAD of `LockIconButton.renderWidget`, draw `LOCK` lit or `UNLOCK`.

- [ ] **Step 6: Hook `Checkbox.renderWidget`.** Replace its only `blitSprite` with a static callback that takes the same arguments as `Any` and primitives. The sprite path tells whether it is selected and highlighted. When the style is off, the callback calls `blitSprite` itself. The text stays vanilla.

- [ ] **Step 7: Build.** Run `./gradlew formatKotlin build > .cache/controls/v12110.log 2>&1`, then `./gradlew :versions:1.21.10:patchedClient > .cache/controls/patched.log 2>&1`. Expected: `BUILD SUCCESSFUL` in both. `patchedClient` fails if a callback is never called.

- [ ] **Step 8: Check in game.** Screenshot the title, pause, options, video, accessibility, sound, language and create world screens into `.cache/controls/12110/`. Expected:
  - Everything listed in Task 2, Step 6.
  - Tab moves the focus ring and Enter, Space and the arrow keys still work.
  - Tooltips appear, and the narrator reads the same text as before.
  - Scrolling the video options never draws a corner outside the list.
  - The title buttons fade in.

### Task 5: Keybinds and text fields on 1.21.10

**Files:** the `KeyEntry` and `EditBox` injectors; `Minecraft12110Controls.kt`; `Injectors.kt`; `12110-hooks.srg`.

**Interfaces:** Consumes Task 4's `render` and `drawButton`. Produces `drawKeycap(button, key, collides, graphics, mouseX, mouseY, partialTick)`, `showCollisionBar(collides: Boolean): Boolean`, `drawFieldWell(box, graphics): Boolean`.

- [ ] **Step 1: Hook `KeyBindsList$KeyEntry.renderContent`.** Assert two `Button.render` calls. Replace the second with `drawKeycap`, loading the entry's `key` and `hasCollision`. Mark, render and clear as in Task 3. Pass `KeycapState.of` the facts `listening` from `(screen as KeyBindsScreen).selectedKey === key`, `unbound` from `key.isUnbound` and `conflict` from `hasCollision`. The label is `key.translatedKeyMessage`.

- [ ] **Step 2: Remove the red bar.** Pass the `hasCollision` read before the `fill` through `showCollisionBar`, which returns false while the style is active. Vanilla's tooltip already names the conflict.

- [ ] **Step 3: Hook `EditBox.renderWidget`.** After the `IFEQ` that follows `isBordered`, call `drawFieldWell` and jump to the same target when it returns true. It returns false when the style is off or an `AbstractContainerScreen` is open. The rest stays vanilla.

- [ ] **Step 4: Build and check in game.** Same two commands as Task 4, Step 7. Expected: the checks in Task 3, Step 5 pass, the hint text in an empty search box still shows, and the command block and chat fields still work.

### Task 6: The Artemis modules button

**Files:** `V189/injector/GuiIngameMenuInjector.kt`, `V12110/injector/PauseScreenInjector.kt`, both controls adapters and `Injectors.kt`, `12110-hooks.srg`.

**Interfaces, produced in both adapters:** `openModules()`, which shows `ModCatalogScreen(ModRegistry.findMods<ConfigurableMod>(), false)`.

- [ ] **Step 1: 1.8.9.** Before `RETURN` in `GuiIngameMenu.initGui`, add a 200 × 20 button with id 18973 at `(width / 2 - 100, height / 4 + 56)`. That row is empty in vanilla: the others are at +8, +32, +80 and +104. At HEAD of `actionPerformed`, open the modules when the id matches, and return.

- [ ] **Step 2: 1.21.10.** Before `RETURN` in `PauseScreen.createPauseMenu`, add a 204 × 20 button at the disconnect button's `x`, 24 units below it, through the screen's own `addRenderableWidget`. Skip it when `disconnectButton` is null or it would not fit on screen.

- [ ] **Step 3: Label.** "Artemis modules", with the small Moonshot mark before it while the style is active. The button is present with the style off too, drawn by Minecraft.

- [ ] **Step 4: Check in game.** Expected: it opens the module menu on both versions, closing that menu returns to the game, and the row does not overlap others at GUI scale 4 in an 854 × 480 window.

### Task 7: Speed, failure and documentation

**Files:** the four docs, plus temporary edits that are removed.

- [ ] **Step 1: Measure.** On the video settings screen in both versions, record 600 frames with the style on and off, uncapped, into `.cache/controls/frames.csv`. Expected: the style adds no more than 0.5 ms to the median frame. If it adds more on 1.21.10, override `drawArc` for quarter circles with `drawTriangleStrip`, since each corner now costs about 10 rectangles, and measure again.

- [ ] **Step 2: Force a failure.** Temporarily throw from `ControlPainter.draw`. Expected on both versions: one log line, the screen opens with Minecraft's controls, sliders still work, and nothing is logged again. Remove the throw.

- [ ] **Step 3: Check Reduce motion.** Switches jump, hover still fades, and the listening key does not pulse.

- [ ] **Step 4: Update the docs.** `UI.md`: replace "Minecraft's own screens stay native", add the danger colours and a Controls section. `MULTIVERSION.md`: the new hook rows, and why `mouseDragged` still runs. `ARCHITECTURE.md`: the `ui.control` package. `VALIDATION.md`: what was run, and what was not.

- [ ] **Step 5: Final build and graph.** Run `./gradlew formatKotlin build`, `patchedClient`, then `graphify update .`. Restore game settings, worlds and key bindings changed while testing. Report results without committing.
