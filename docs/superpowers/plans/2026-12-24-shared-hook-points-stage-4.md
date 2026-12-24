# Shared Hook Points, Stage 4 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Rules written once per version are written once in `core`, and no injector names a mod, with no change the player can see.

**Architecture:** `core` gains one type per rule. It owns the state and the decisions, and each version passes in facts from the game. Hooks keep their targets, names and signatures, so no patched class changes. That proves only that the hooks are intact, so each rule also gets its own check before and after.

**Tech Stack:** Kotlin, Gradle. Java 8 runs 1.8.9 and Java 21 or later runs 1.21.10.

**Spec:** [2026-12-24-shared-hook-points-design.md](../specs/2026-12-24-shared-hook-points-design.md), section "Rules that move to core". Stage 3 is [pull request 10](https://github.com/ConditionedHair/artemis/pull/10).

`CORE`, `V189` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis`, `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`.

## Global Constraints

- Work on `refactor/hook-points-stage-4`, in its own worktree, from `main` at `6639c38`.
- No code comments. No unit tests. No commits unless the user asks. Never touch the user's `ModRegistry.kt` or `AGENTS.md` edits.
- `core` compiles without Minecraft or LWJGL. Injector callbacks use only `Any`, primitives and JDK types.
- Patched bytecode stays identical on both versions. A difference means a hook changed by mistake.
- **Line limits:** 6,734 lines of Kotlin in `versions/1.8.9/src` and 3,656 in `versions/1.21.10/src`. The second is 3 below today, because stage 3 ended 3 over the design's limit.
- **Drop rule:** if Task 2, 3, 4, 6 or 7 leaves the two versions together with more lines than before it, undo that task and record why in the spec. The tasks do not depend on each other.
- Run the game only in copied game folders, never in `.minecraft`.
- **Checkpoint**, for every task: `sh .cache/hooks/tool/checkpoint.sh <name> before4`. Expected every time: `45 checked, 0 failed`, `34 checked, 0 failed`, and both versions identical to `before4`.

## Review Focus

1. **A ping is closed while it is still connecting:** the late connection is closed, nothing is sent, and the result stays empty. (Task 2)
2. **The player leaves with an Ender Chest open, or changes dimension after closing one:** its contents never show in the next world. (Task 3)
3. **The window is resized while the worlds screen is open:** the screen keeps its search text and selection, because 1.8.9 calls `initGui` again. (Task 4)
4. **The inventory model is drawn while Show in Inventory and Show Own Nametag differ, or its drawing throws:** the inventory setting applies only inside the inventory, and the depth returns to 0. (Task 6)
5. **Entity Culling is turned off, or the player becomes a spectator on 1.21.10, while something is hidden:** it is drawn again on the next frame. (Task 7)

## Decisions

- **The order puts drawing last.** Ping, Ender Chest, screens and the leftover hooks can be checked by their results. Nametags and culling need the picture compared, so they come after.
- **Nametag drawing stays in each version.** 1.8.9 draws in GL immediate mode and 1.21.10 fills buffers. The design moves only the rules.
- **`EnderChestSession` loses its type parameter.** Each version now returns copied stacks already wrapped as `GameItemStack`. The second copy on every read goes, because the only reader draws the stacks and never changes them.
- **The 1.8.9 Ender Chest window comes from the screen, not from `player.openContainer`.** `GuiContainer.initGui` sets one from the other, so they match while the chest is open.
- **`onUse` on 1.8.9 stays a direct call.** Only 1.8.9 has to look at the targeted block, because its server can send a custom title. 1.21.10 recognises the chest by its translation key.
- **The eight leftover hooks ask one object, `VanillaOverrides`.** It answers with Minecraft's own behaviour when a mod is absent. Someone adding a version can read that one file to see what has to be asked.
- **Spectators stay different.** 1.21.10 turns culling off for spectators and 1.8.9 does not, so each version passes whether culling is allowed.
- **One bug is left alone.** `LegacyAnimationsMod.shouldSwingWhileUsing` does not check that the mod is enabled, so from the code, Old Block Hitting keeps restarting swings after Old Animations is turned off. This stage must not change behaviour. The user decides whether to fix it separately.

## What was checked in the code

Do not derive these again.

- `LatencyHud` is the only caller of `observations.ping`, and `InventoryHud` the only reader of `enderChestContents`.
- `StatusPing` must not be an abstract class that starts its thread in the constructor. The thread could run before the subclass is ready. It takes a function instead.
- Connecting blocks the ping thread on both versions. On 1.21.10 `tick` also has a third state, still connecting, which is not a failure.
- `observations.connection.session` is empty without a world. Resetting the Ender Chest session when it is empty matches today, because a missing world already resets it.
- `EntityRenderer` checks for a world before `renderWorld`, so `renderEntities` never runs without one. Passing `theWorld != null` to culling clears nothing new.
- Until the first frame 1.21.10 bypasses culling and 1.8.9 does not, but nothing is marked hidden yet on either.
- `EntityRendererInjector` on 1.8.9 compares `ArtemisClient.version` with 1.8.9. That is always true there.
- `ENTITY_CULLING_VERSIONS` includes both versions. `docs/VALIDATION.md` lists Entity Culling as never checked in the game, so Task 1 records what it does today.

## Files

| File | Change |
| --- | --- |
| `CORE/platform/StatusPing.kt` (new) | Thread, lock, timing and completion |
| `CORE/platform/EnderChestSource.kt` (new) | What a version supplies, with `EnderChestWindow` |
| `CORE/mod/impl/inventory/EnderChestTracker.kt` (new) | Ticking, closing and resetting around `EnderChestSession` |
| `CORE/ui/screen/ScreenHost.kt` (new) | Opening, closing, input, drawing and the fallback |
| `CORE/mod/VanillaOverrides.kt` (new) | The answers the eight leftover hooks need |
| `CORE/mod/impl/optimizations/culling/EntityCulling.kt` (new) | When culling runs and what it hides |
| `CORE/mod/impl/nametag/NametagVisibility.kt` | The camera rule and inventory depth |
| Both versions: `StatusPing`, `EnderChestTracker` (renamed `EnderChest`), `ui/ArtemisScreen`, `Nametags`, `EntityCulling`, `Platform` | Supply facts only |
| Eight injectors, listed in Task 5 | Call `VanillaOverrides` |
| `.cache/hooks/`, `.cache/game/` | Throwaway tools from earlier stages. Never committed |

---

### Task 1: Baseline

Copy `.cache/hooks/`, `.cache/game/` (without `runs/`), `.cache/minecraft/` and `.cache/vanilla12110/` from the stage 3 worktree. Update the worktree path at the top of `game/run.sh` and `game/runj.sh`.

**Interfaces:**
- Produces: `.cache/hooks/before4/`, and `.cache/game/before4/` with each script's output and pictures.

- [x] **Step 1:** Run `sh .cache/hooks/tool/checkpoint.sh before4 before4`. Expected: `45 checked, 0 failed` and `34 checked, 0 failed`.
- [x] **Step 2:** Add these commands to both game probes. They read state or change settings, and add no behaviour.
  - `ping <address>`: starts `observations.ping`, ticks it every game tick, and prints whether it completed, its result and the time taken. `ping <address> close` closes it after one tick.
  - `ender`: the names and counts in `enderChestContents`, or `none`.
  - `set <mod> <setting> <value>`: changes a setting, or `enabled`.
  - `culled`: how many entities and block entities `CullingEngine` hides now, by type.
  - `resize <width> <height>`: resizes the game window.
- [x] **Step 3:** Write a `ping` script for each version, using `fakeserver.py`:

| Address | Expected |
| --- | --- |
| Port 26001, no delay | Completes with a small result |
| Port 26003, 400 ms delay | A result of 400 or a little more |
| Port 26006, never answers, with `close` | Completes with no result |
| A closed local port | Completes with no result |
| `nothing.invalid` | Completes with no result |

- [x] **Step 4:** Write an `ender` script for each version. Print `ender` after each step:

| Step | Expected |
| --- | --- |
| Join a new world | `none` |
| Open an Ender Chest holding 5 diamonds | 5 diamonds |
| Close it | 5 diamonds |
| Open a chest renamed to "Ender Chest", holding dirt | Still 5 diamonds |
| Reopen the Ender Chest, take 2 and close | 3 diamonds |
| Go to the Nether, through a portal on 1.8.9 and by command on 1.21.10 | `none` |
| Leave with the chest open and join again | `none` |

- [x] **Step 5:** Write a `tags` script for each version. The scene has the player in third person, a named armour stand, a named pig, and a named pig behind a wall. A second player needs multiplayer, so it is not covered. Take a picture for each: Nametags off, on, Hide All, HUD hidden with each of the three F1 switches, Show Own Nametag off, sneaking, and the inventory with Show in Inventory off and on. Fix the time, weather and camera, and turn off the mobs' AI, so pictures can be compared.
- [x] **Step 6:** Write a `cull` script for each version. Put pigs, a named pig and chests behind a wall. Print `culled` with Entity Culling off and on, with Block Entities off, with Nametags Through Walls off and on, while riding one of the pigs, and as a spectator. Turn culling off while pigs are hidden and print it on the next frame.
- [x] **Step 7:** Write an `overrides` script for 1.8.9. Take pictures of chat with and without text shadow and background, a dropped item with Item Physics on and off, and red armour on damage. Print the FOV while standing and sprinting, with FOV Modifier off and on, and the swing progress while blocking and attacking with Old Block Hitting off and on. On 1.21.10, take only the two chat shadow pictures. Check capes with a local picture in the cape cache rather than a download.
- [x] **Step 8:** Run every new script twice on the unchanged build, along with the stage 1 `play` script, the worlds screen scripts and `12110menus`. Expected: the tables above, and the two runs match. If the unchanged build does something else, fix the script before going on. If the script is right, record what the game does today: later tasks must match it.

---

### Task 2: Server ping

**Files:**
- Create: `CORE/platform/StatusPing.kt`
- Modify: `V189/Minecraft189StatusPing.kt`, `V12110/Minecraft12110StatusPing.kt`, both `GameObservations`
- Check: `.cache/hooks/probe/RulesProbe.java`, run by `.cache/hooks/probe/run.sh`

**Interfaces:**
- Produces:

```kotlin
interface StatusConnection : AutoCloseable {
	fun request()
	fun tick(): Boolean
	override fun close()
}

class StatusPing(private val connect: (StatusPing) -> StatusConnection?) : PingRequest {
	fun answered(sendPing: (Long) -> Unit)
	fun ponged()
	fun failed()
}
```

  `connect` runs on the ping's own thread and returns null if the address does not resolve or the ping is already `complete`. `request` sends the status request. `tick` returns false once the connection has ended.

- [x] **Step 1:** Write `RulesProbe.java` and add it to `run.sh`, with a fake connection that counts its calls:

| Case | Expected |
| --- | --- |
| `answered`, 50 ms, `ponged` | `complete`, a result from 50 to 80, closed once |
| `answered` twice | The ping is sent once |
| `ponged` without `answered` | `complete`, no result |
| `close` while `connect` is blocked, which then returns | `request` never called, the connection closed once |
| `connect` returns null, or throws | `complete`, no result |
| `request` throws | `complete`, no result, closed |
| `tick` returns false, or throws | `complete`, no result, closed |
| `failed` after `ponged` | The result stays |

- [x] **Step 2:** Run it. Expected: it does not compile, because `StatusPing` does not exist.
- [x] **Step 3:** Write `StatusPing` from the shared parts of the two classes. Keep the daemon thread's name, `Artemis-status-ping`, the lock around accepting and finishing, and closing outside the lock. A failure while closing is ignored.
- [x] **Step 4:** Reduce each version's class to a `StatusConnection` and a listener that calls `answered`, `ponged` and `failed`.
  - 1.8.9: `request` sends the handshake with protocol 47, then the query. The handler is set before the connection is returned, as now.
  - 1.21.10: `request` calls `initiateServerboundStatusConnection`, then sends the request. `tick` returns true while `isConnecting`, and calls `handleDisconnection` before returning false.
- [x] **Step 5:** Run `RulesProbe`. Expected: every case passes.
- [x] **Step 6:** Run the `ping` script on both versions. Expected: the same outcomes as Task 1.
- [x] **Step 7:** Checkpoint `ping`, and count the lines.

---

### Task 3: Ender Chest

**Files:**
- Create: `CORE/platform/EnderChestSource.kt`, `CORE/mod/impl/inventory/EnderChestTracker.kt`
- Modify: `CORE/mod/impl/inventory/EnderChestSession.kt`, `CORE/mod/impl/inventory/InventoryHud.kt`, `CORE/platform/GamePlatform.kt`, `CORE/client/ArtemisClient.kt`, both platforms, `V189/injector/MinecraftInjector.kt`
- Rename: `Minecraft189EnderChestTracker` to `Minecraft189EnderChest`, and `Minecraft12110EnderChestTracker` to `Minecraft12110EnderChest`

**Interfaces:**
- Produces:

```kotlin
class EnderChestWindow(
	val identity: Any,
	val size: Int,
	val actualEnderInventory: Boolean,
	val matchesEnderTitle: Boolean,
	val slots: () -> List<GameItemStack?>,
)

interface EnderChestSource {
	val world: Any?
	fun window(screen: Any?): EnderChestWindow?
}

object EnderChestTracker {
	val contents: List<GameItemStack?>?
	fun registerEvents()
	fun useTarget(enderChest: Boolean)
}
```

  `GamePlatform.enderChestContents` becomes `abstract val enderChest: EnderChestSource`. `window` returns null for any screen that is not a chest. `slots` returns copies, with null for empty slots.

- [x] **Step 1:** Add `EnderChestSession` cases to `RulesProbe`: a window named "Ender Chest" counts only within 20 ticks of `useTarget(true)`, a real one always counts, a window that is not 27 slots never does, contents survive closing, and a new world, player or connection clears them. Expected: it does not compile, because the session still has a type parameter.
- [x] **Step 2:** Remove the type parameter and `copy` from `EnderChestSession`, and move `EnderChestWindow` to `platform`.
- [x] **Step 3:** Write `EnderChestTracker`. The world comes from the source, the player from `observations.clientPlayer`, and the connection from `observations.connection.session`.
  - On `TickEvent`: retain the session, then call `useTarget(false)` if a screen is open that is not a chest, then tick with the window of `platform.currentScreen`.
  - On `ContainerCloseEvent`: if the screen has a window, retain the session and close with it.
  - On `CloseGameEvent`: reset. Reading `contents` and calling `useTarget` retain the session first.
- [x] **Step 4:** Reduce each version to its source. Take the listeners out of both platforms and register `EnderChestTracker` in `ArtemisClient.registerClientFeatures`. `Minecraft189EnderChest.onUse` keeps its block check and passes the answer to `EnderChestTracker.useTarget`. `InventoryHud` reads `EnderChestTracker.contents`.
- [x] **Step 5:** Run `RulesProbe`, then the `ender` script on both versions. Expected: every case passes, and the same output as Task 1.
- [x] **Step 6:** Checkpoint `ender`, and count the lines.

---

### Task 4: Screen host

**Files:**
- Create: `CORE/ui/screen/ScreenHost.kt`
- Modify: `V189/ui/ArtemisScreen.kt`, `V12110/ui/ArtemisScreen.kt`

**Interfaces:**
- Produces:

```kotlin
class ScreenHost(private val content: RetainedScreen?) {
	val hidesHud: Boolean
	fun opened()
	fun closed()
	fun input(current: Boolean, action: Screen.() -> Unit)
	fun render(scope: (() -> Unit) -> Unit)
}
```

  `current` is whether Minecraft's current screen is this one. `scope` runs the drawing it is given inside the version's own render state.

- [x] **Step 1:** Write `ScreenHost`. The constructor sets `content.hosted`.
  - `opened` does nothing without content, or when already open.
  - `closed` does nothing without content. Otherwise it calls `cancelInteraction`, then `exit` through `ReplacedScreens.attempt`.
  - `input` goes to `ScreenController.inputScreen` without content. With content it needs `current`, and goes through `attempt`.
  - `render` goes through `attempt`, with `scope` inside it, so a failure in the version's own state also falls back. Inside `scope` it calls `beginScreenLayer`, then `renderScreen`.
- [x] **Step 2:** Use it in both versions. These stay where they are: key repeat, the held button and the default background on 1.8.9, and the wheel, the pause rule and closing capturing screens in `removed` on 1.21.10. `replacing` and the check that returns to Minecraft's screen also stay, because they need Minecraft's classes.
- [x] **Step 3:** On both versions, run the worlds screen scripts and add: resize with text in the search field and a world selected, open Create New World and cancel, and force a failure while drawing. Expected: the text and selection stay, the same host returns, and Minecraft's own screen opens with one logged line. Compare with the same steps on the Task 1 build.
- [x] **Step 4:** Open Modules and the HUD editor, type in the search field, and press Escape. Expected: each letter appears once and the screens close.
- [x] **Step 5:** Checkpoint `screens`, and count the lines.

---

### Task 5: Hooks that still name a mod

**Files:**
- Create: `CORE/mod/VanillaOverrides.kt`
- Modify: `V189/injector/`: `LayerArmorBaseInjector`, `RenderEntityItemInjector`, `GuiIngameInjector`, `AbstractClientPlayerInjector`, `EntityRendererInjector`, `GuiNewChatInjector`, `ItemRendererInjector`. `V12110/injector/ChatComponentInjector.kt`

**Interfaces:**
- Produces:

```kotlin
object VanillaOverrides {
	val chatTextShadow: Boolean
	val chatBackgroundScalar: Int
	val combinesArmorTextures: Boolean
	val cachesHud: Boolean
	fun capeTexture(playerName: String?): Any?
	fun fieldOfView(base: Float, previous: Float, current: Float, partialTicks: Float, sprinting: Boolean): Float
	fun transformHeldItem(renderer: FirstPersonItemRenderer, equipProgress: Float, swingProgress: Float)
	fun transformDroppedItem(
		transform: ModelTransform, x: Double, y: Double, z: Double, groundScaleY: Float,
		bobOffset: Float, onGround: Boolean, motionX: Double, motionY: Double,
	): Boolean
	fun swingsWhileUsing(hasHeldItem: Boolean, isUsingItem: Boolean, isAttacking: Boolean, isUsing: Boolean, targetsBlock: Boolean): Boolean
	fun restartsSwing(isSwingInProgress: Boolean, swingProgress: Int, hasteAmplifier: Int?, fatigueAmplifier: Int?): Boolean
}
```

- [x] **Step 1:** Add `RulesProbe` cases with no mod registered: shadow on, scalar 1, armour not combined, HUD not cached, no cape, `fieldOfView(70f, 1f, 1.2f, 0.5f, true)` equal to 77 within 0.001, a held item transformed with swing 0, and the dropped item and swing questions false. Expected: it does not compile.
- [x] **Step 2:** Write `VanillaOverrides`. Each member asks its mod's `instance` and gives the answer above when there is none, exactly as the injector does today.
- [x] **Step 3:** Call it from the eight injectors. Callback names and signatures do not change. Drop the version comparison in `EntityRendererInjector`.
- [x] **Step 4:** Run `grep -rn 'import.*artemis\.mod\.impl' versions/*/src --include='*Injector.kt'`. Expected: nothing.
- [x] **Step 5:** Run `RulesProbe` and the `overrides` scripts. Expected: every case passes, the same numbers, and pictures that match Task 1.
- [x] **Step 6:** Checkpoint `overrides`, and count the lines.

---

### Task 6: Nametags

**Files:**
- Modify: `CORE/mod/impl/nametag/NametagVisibility.kt`, `V189/nametag/Minecraft189Nametags.kt`, `V12110/nametag/Minecraft12110Nametags.kt`

**Interfaces:**
- Produces, on `NametagVisibility`:

```kotlin
fun visible(category: Category, hiddenHud: Boolean, style: NametagStyle? = NametagsMod.currentStyle()): Boolean
fun guiEnabled(vanilla: Boolean, category: Category, hiddenHud: Boolean, style: NametagStyle? = NametagsMod.currentStyle()): Boolean
fun hidesAsCamera(entity: Any, camera: Any?, player: Any?, thirdPerson: Boolean, style: NametagStyle? = NametagsMod.currentStyle()): Boolean
fun <T> inInventory(action: () -> T): T
```

  `selfVisible` becomes private.

- [x] **Step 1:** Add `RulesProbe` cases, passing the style in:

| Case | Expected |
| --- | --- |
| No style: `visible`, and `guiEnabled` with vanilla true and false | true, true, false |
| Hide All, for each category | Hidden |
| HUD hidden, with one F1 switch on | Only that category is visible |
| `hidesAsCamera` for an entity that is not the camera | false |
| The camera is another entity, not the player | true |
| The player, no style | true |
| The player, Show Own on, third person and first person | false, true |
| The same inside `inInventory`, Show in Inventory off and on | true, false |
| `inInventory` throws, or is nested | The depth returns to what it was |
| An entity whose `equals` is always true, but is not the camera | false |

  Expected: it does not compile.
- [x] **Step 2:** Write the rules. Compare entities with `===`, because on 1.8.9 `Entity.equals` compares only ids.
- [x] **Step 3:** Use them in both versions. Each keeps `category`, reading `hideGUI` and the camera mode, and all drawing. On 1.21.10 `nameVisible` stays as `vanilla && visible(…)`.
- [x] **Step 4:** Run `RulesProbe` and the `tags` script on both versions. Expected: every case passes, and every picture matches Task 1 where nothing moves. Look at any that differ, and explain them.
- [x] **Step 5:** Checkpoint `nametags`, and count the lines.

---

### Task 7: Entity culling

**Files:**
- Create: `CORE/mod/impl/optimizations/culling/EntityCulling.kt`
- Modify: `CORE/mod/impl/optimizations/culling/CullingSnapshot.kt`, `V189/Minecraft189EntityCulling.kt`, `V12110/Minecraft12110EntityCulling.kt`

**Interfaces:**
- Produces:

```kotlin
object EntityCulling {
	val open: CullingSnapshot?
	val labelsStayVisible: Boolean
	val blockEntitiesActive: Boolean
	fun begin(allowed: Boolean, snapshot: (distance: Int) -> CullingSnapshot)
	fun submit()
	fun entityVisible(vanilla: Boolean, entity: Any): Boolean
	fun blockEntityHidden(blockEntity: Any): Boolean
}
```

  `CullingSnapshot` gains `fun addBlock(handle: Any, x: Int, y: Int, z: Int)`, which adds the box from 1 below to 2 above on each axis.

- [x] **Step 1:** Write it.
  - `begin` drops any open snapshot first. If culling is not allowed or the mod's culling is off, it clears `CullingEngine` and stops. Otherwise it builds a snapshot only when `wantsSnapshot()` is true.
  - `labelsStayVisible` is read once in `begin`: Nametags Through Walls is on, and Nametags is not hiding everything.
  - `submit` passes the open snapshot to the engine and drops it. Without one it does nothing.
  - `entityVisible` and `blockEntityHidden` hide nothing when the last `begin` was not allowed, or before the first one. They read the mod's settings at the time of the call, as now.
- [x] **Step 2:** Use it in both versions. 1.8.9 begins, fills and submits in `beforeEntities`, and passes `theWorld != null`. 1.21.10 begins in `beginFrame`, fills as entities are considered, and submits in `endFrame`. It passes that there is a level and the player is not a spectator. The block lookup and each version's own exceptions in `alwaysDrawn` stay.
- [x] **Step 3:** Run the `cull` script on both versions. Expected: the same types and counts as Task 1 in every setting, and nothing hidden on the frame after culling is turned off.
- [x] **Step 4:** Culling runs for every entity on every frame, so measure it. With 300 pigs in view and Entity Culling on, compare median frame time with the Task 1 build in 3 alternating runs of 600 frames. Expected: at most 0.1 ms more. If it is more, find the cause before going on.
- [x] **Step 5:** Checkpoint `culling`, and count the lines.

---

### Task 8: Behaviour and docs

**Files:**
- Modify: `docs/ARCHITECTURE.md`, `docs/MULTIVERSION.md`, `docs/NAMETAGS.md`, `docs/OPTIMIZATIONS.md`, `docs/VALIDATION.md`, the spec

- [x] **Step 1:** Run every Task 1 script, and the stage 3 input scripts, on the final build of both versions. Expected: the same results, and no new `[Artemis]`, verification or mapping error in the logs.
- [x] **Step 2:** Run all of `.cache/hooks/probe/run.sh`. Expected: the engine, sprite, event and rules probes all pass.
- [x] **Step 3:** Count injectors and lines. Expected: 45 and 34 patched classes, and no more than 6,734 and 3,656 lines. If either version has more, stop and tell the user. Also report how much `core` grew.
- [x] **Step 4:** Update the docs.
  - `docs/ARCHITECTURE.md`: the platform table lists `enderChest` instead of `enderChestContents`. Under the seam rules, say what `StatusPing`, `EnderChestTracker`, `ScreenHost`, `EntityCulling` and `VanillaOverrides` own. The Events table names `EnderChestTracker`.
  - `docs/MULTIVERSION.md`: the adapter list, the list of what `core` holds, and the steps for a new version, which should point at `VanillaOverrides`, `EnderChestSource` and `StatusConnection`.
  - `docs/NAMETAGS.md` and `docs/OPTIMIZATIONS.md`: where the rules live. `===` for entities, and why spectators differ.
  - `docs/VALIDATION.md`: a row with what was and was not checked. Move Entity Culling out of "Checked offline only" only for the cases the `cull` script covered. List a second player, a real server and physical input as not checked.
  - The spec: link this plan in the status line, and record any dropped row.
- [x] **Step 5:** Confirm that no probe is left in the sources, run the checkpoint once more as `stage4`, and copy the evidence to `.cache/hook-points/stage4/` in the main checkout. Run `graphify update .` there once this code is merged.
