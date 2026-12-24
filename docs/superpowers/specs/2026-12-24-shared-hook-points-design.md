# Shared hook points

Status: approved 2026-12-24. Stage 1: [plan](../plans/2026-12-24-shared-hook-points-stage-1.md). Stage 2: [plan](../plans/2026-12-24-shared-hook-points-stage-2.md). Stage 3: [plan](../plans/2026-12-24-shared-hook-points-stage-3.md). Stage 4: [plan](../plans/2026-12-24-shared-hook-points-stage-4.md).

## Intent

Make a new Minecraft version cheaper to add. Each entrypoint in `versions/` has to be found, patched and checked again for every version, so there should be fewer of them, they should be simpler, and what happens after them should live in `core`.

The next versions are assumed to be modern ones, closer to 1.21.10 than to 1.8.9.

**Goals**

- Fewer patched classes on 1.21.10, with no change the player can see.
- Simple hooks need no handwritten bytecode.
- No injector names a mod or contains an obfuscated name.
- Rules written twice today are written once in `core`.

**Non-goals**

- A module shared by modern versions. Decide that when a second modern version exists.
- Fewer patched classes on 1.8.9. It has no named sprites, and its buttons are drawn from several places. It still gains from the other goals.
- Changing `KeyPressEvent` and `KeyReleaseEvent`. See [Events](#events).
- Rewriting the 1.8.9 rendering optimisations.

**It has failed if** a control, list or setting behaves differently, a styling failure no longer falls back to Minecraft's drawing, or `versions/` ends up with more code than before.

## Approaches

| Approach | Trade-off |
| --- | --- |
| Events only | Lowest risk. Removes feature names from hooks, but the number of patches stays the same |
| **Shared hook points, then events (chosen)** | Fewer patches and less version code. Each shared hook sees more than it needs, so it must ignore the rest cheaply |
| One module for modern versions | Could save the most, but the right split is a guess with one modern version |

## Shared hook points on 1.21.10

Two hooks replace nine injectors, taking 1.21.10 from 41 to 34.

| Hook | Replaces |
| --- | --- |
| `AbstractWidget.render`, around its `renderWidget` call | `LockIconButton`, `PageButton`, `TabButton`, `CenteredIcon` |
| `GuiGraphics.blitSprite(RenderPipeline, ResourceLocation, IIIII)` HEAD | `Checkbox`, `EditBox`, `AbstractScrollArea`, `PackEntry`, `TooltipRenderUtil`, and the sprite patch in `OnlineServerEntry` |

**Widget hook.** `render` is final, and it sets `isHovered` before it calls `renderWidget`. The hook has two jobs:

- It draws the four widgets above and skips `renderWidget` for them. `CenteredIcon` counts only for the language and accessibility icons, as now.
- It records the widget being drawn, for the sprite hook. Widgets nest, so this is a stack: push before `renderWidget`, pop after it. Clear it at the start of each frame in case a draw threw.

**Two injectors must stay, `AbstractButton` and `AbstractSliderButton`.** Some subclasses do more work after calling `super.renderWidget`, and skipping the whole call would lose it:

- `OptionInstanceSliderButton` applies a delayed option there, 600 ms after the last change. Skipping it would leave those settings unapplied.
- `SpriteIconButton$TextAndIcon` draws its icon there.

**Sprite hook.** The simpler overload that takes a position and size calls this one, so it sees every sprite the replaced injectors catch today. It checks the sprite's name in a fixed table and returns at once when the name is absent.

| Sprite | Condition | Draws |
| --- | --- | --- |
| `widget/checkbox…` | Current widget is a `Checkbox` | The box |
| `widget/text_field…` | Current widget is an `EditBox`. Multi-line fields share this sprite and stay vanilla | The well |
| `widget/scroller`, `widget/scroller_background` | Current widget is an `AbstractScrollArea` | Thumb and track |
| `server_list/…`, `transferable_list/…` | None | Arrows and ping bars |
| `tooltip/background`, `tooltip/frame` | Only these exact names, so an item with its own frame keeps it. The frame is hidden only if the background was drawn | The panel, inset from the larger sprite |

The table from sprite name to drawing lives in `core`, because those names are likely to be shared by modern versions. Whether a style applies stays with `styled()`, so container screens remain vanilla.

## Simpler hooks

`@Inject` callbacks take no arguments today. The engine gains these forms:

| Callback | Effect |
| --- | --- |
| At `HEAD` or `RETURN`, returns nothing | Notified, with the target's receiver and leading arguments as `Any` or primitives |
| At `HEAD` of a void method, returns `Boolean` | `true` skips the method |
| At `HEAD`, names an argument | The result replaces that argument |
| At `RETURN`, takes the returned value first | The result replaces it |

- The engine checks the callback's signature against the target when it transforms, and fails with both names if they differ.
- It keeps today's checks: applied once, and no branch added to a method that starts with a frame.
- Anything else stays a `@Modify`. `AbstractClientPlayer.getSkin` is one, because its receiver is not live at the return.
- `returnIf`, `requireInstructionFirst`, `callsTo`, `redirect`, and the reflective `field` and `method` helpers move from both versions into `core`.

Eight 1.21.10 injectors contain obfuscated names: `KeyboardInput`, `InventoryScreen`, `NameTagStorage`, `LivingEntityRenderer`, `EntityRenderer`, `GameRenderer`, `ChatComponent` and `MouseHandler`. Those names move to `12110-hooks.srg`.

## Events

**The rule:** a hook that reports something raises an event. A hook that asks something calls one `core` function and uses its answer. Events therefore need no way to cancel, and `EventManager` does not change.

| Event | Replaces |
| --- | --- |
| `InputEvent(code, action)`, for every key and mouse button, in the LWJGL 2 numbers settings use | Direct calls to `KeystrokesInput`, `InputGeneration` and the 1.8.9 splash |
| `PlayerJumpEvent(entity)` | Direct calls to `KeystrokesInput.onJump` |
| `PlayerAttackEvent`, always raised | The `ReachDistanceHud` check in both versions |
| `ContainerCloseEvent(screen)` | Direct calls to the Ender Chest trackers |

**`KeyPressEvent` stays as it is.** 1.8.9 raises it while a screen is open and `ScreenController` relies on that. 1.21.10 does not, because `ArtemisScreen` forwards keys itself. Raising it from `InputEvent` would type every character twice on one of them.

**Never an event:** culling checks, quad sorting, cloud, terrain and GL state. They run too often, so they keep direct calls.

## Rules that move to core

| Rule | `core` owns | Each version supplies |
| --- | --- | --- |
| Nametags | Visibility, the camera entity rule, inventory depth | Entity category, whether it is the player, view and HUD state |
| Ender Chest | Session, ticking and closing | The open window, a stack copy, and on 1.8.9 the targeted block |
| Server ping | Thread, lock, timing and completion | Connect, send, tick and close |
| Culling | Whether the mod hides an entity or block entity, and whether labels keep it visible | The snapshot and the block lookup |
| Screen host | Open and close, input forwarding and the fallback | A Minecraft screen that calls it |

Hold to delete already lives in `HoldToConfirm`. What remains in each version is reading Minecraft's server list, so it stays.

## Order

Merge pull request 7 first. Each stage is its own branch and leaves both versions working.

1. **Engine:** the new `@Inject` forms, shared helpers and mapped names. Convert the simple hooks.
2. **Hook points:** the two 1.21.10 hooks.
3. **Events:** the four above.
4. **Rules:** one row of the table at a time.

After each stage, count injectors and lines in both versions. Drop a row of stage 4 if it would add more version code than it removes.

## Checks

There are no unit tests. For every stage:

- `./gradlew formatKotlin build :versions:1.21.10:patchedClient` passes.
- Compare the patched bytecode of every touched class before and after, on both versions. Stage 1 may change only callback names, signatures and equivalent instruction order. Explain any other difference.
- Launch both versions and read the log for verification, mapping and `[Artemis]` errors.

| Stage | In game |
| --- | --- |
| 2 | The 1.21.10 rows of [Styled controls](../../VALIDATION.md#styled-controls) and [Styled lists](../../VALIDATION.md#styled-lists). Drag Render Distance and confirm it applies. Multi-line fields, item tooltips with their own frame, container screens, and Realms buttons if an account is available. A forced failure in each hook |
| 2 | Median frame time in a world and on Video Settings, off and on, at most 0.5 ms more, as before |
| 3 | Keystrokes, CPS, reach, the jump tile, splash dismissal on 1.8.9, typing in the Modules screen on both |
| 4 | [Nametags](../../NAMETAGS.md), Ender Chest contents after closing and after changing world, ping to a reachable and an unreachable server, culling with labels on and off, the worlds screen and its fallback |

## Calls left to the builder

- The annotation syntax for the new `@Inject` forms.
- Names and packages of the new `core` types, within the existing layout.
- Whether the sprite table compares strings or cached sprite identities. Measure first.

`docs/MULTIVERSION.md`, `docs/ARCHITECTURE.md` and `docs/VALIDATION.md` are updated with each stage.
