# Shared Hook Points, Stage 3 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Hooks that report input, jumps, attacks and closing containers raise an event instead of calling a feature by name, with no change the player can see.

**Architecture:** Each version translates its own key and button codes once and raises an `InputEvent`. Keystrokes, the HUD cache counter and the 1.8.9 splash listen to it. Jumps, attacks and container closes become events the same way. Hooks keep their targets, names and signatures, so no patched class changes.

**Tech Stack:** Kotlin, Gradle. Java 8 runs 1.8.9 and Java 21 or later runs 1.21.10.

**Spec:** [2026-12-24-shared-hook-points-design.md](../specs/2026-12-24-shared-hook-points-design.md), section "Events". Stage 2 is [pull request 9](https://github.com/ConditionedHair/artemis/pull/9).

`CORE`, `V189` and `V12110` stand for `core/src/main/kotlin/com/github/conditioner/artemis`, `versions/1.8.9/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft189` and `versions/1.21.10/src/main/kotlin/com/github/conditioner/artemis/platform/minecraft12110`.

## Global Constraints

- Work on `refactor/hook-points-stage-3`, in its own worktree, from `main` at `6f50f40`.
- No code comments. No unit tests. No commits unless the user asks. Never touch the user's `ModRegistry.kt` or `AGENTS.md` edits.
- `EventManager`, `KeyPressEvent` and `KeyReleaseEvent` do not change. Raising `KeyPressEvent` from `InputEvent` would type each character twice on one version.
- Patched bytecode stays identical on both versions. A difference means a hook changed by mistake.
- `core` compiles without Minecraft or LWJGL. Injector callbacks use only `Any`, primitives and JDK types.
- Neither version ends with more Kotlin than now: 6,737 lines in `versions/1.8.9/src` and 3,656 in `versions/1.21.10/src`.
- Run the game only in copied game folders, never in `.minecraft`.
- **Checkpoint**, for every task: `sh .cache/hooks/tool/checkpoint.sh <name> before3`. It runs `formatKotlin`, `build` and `patchedClient`, makes a JVM link every patched class, and compares the disassembly with `before3`. Expected every time: `45 checked, 0 failed`, `34 checked, 0 failed`, and both versions identical to `before3`.

## Review Focus

1. **A key is held down:** repeats never count as clicks and never refresh the HUD cache. (Task 2)
2. **A key Artemis has no code for, while Attack is unbound:** both are code 0, and the press must not count as a click. (Tasks 2 and 4)
3. **A key pressed while 1.8.9's splash fades out:** the splash goes away and the title screen still gets the key. (Task 4)
4. **Single player, where the server shares the process:** the server's copy of the player jumps too, and on 1.8.9 it repeats each attack. Both run on the server thread, and only the local player's own may count. (Tasks 3 and 4)
5. **The world closes with an Ender Chest open:** nothing fails, and its contents are not shown in the next world. (Task 4)

## Decisions

- **`InputEvent` has no character.** The design lists one, but nothing would read it, and 1.21.10 could only ever send `'\u0000'` because it reports typed characters separately. Typing keeps using `KeyPressEvent`.
- **Code 0 means a key with no LWJGL 2 number.** The event is still raised, because any key dismisses the splash. Listeners that need a real key ignore it, as they do now.
- **`Minecraft189EnderChestTracker.onUse` stays a direct call.** Only 1.8.9 needs the targeted block. Stage 4 covers it.
- **Eight injectors still name a mod afterwards:** `LayerArmorBase`, `RenderEntityItem`, `GuiIngame`, `AbstractClientPlayer`, `EntityRenderer`, `GuiNewChat` and `ItemRenderer` on 1.8.9, and `ChatComponent` on 1.21.10. They ask for an answer, so they are not events. The design's goal covers them but none of its stages does, so the stage 4 plan has to.

## What was checked in the code

Do not derive these again.

- `ClickRateHud` and `ReachDistanceHud` support both versions, and `ModRegistry` always creates them. So `KeystrokesInput.registerEvents` always runs at startup, and today's `ReachDistanceHud` check is always true.
- `Minecraft189Platform` is created inside `ArtemisClient.initialize`, before the first splash frame and before any input is read.
- On 1.8.9 every `Mouse.next` and `Keyboard.next` in `runTick` and `GuiScreen.handleInput` already goes through `Minecraft189Input`. Mouse motion has button -1 and raises nothing.
- On 1.21.10, `KeyboardHandlerInjector.dropsRepeat` runs before `keyPress`, so repeats of a key that started a hold raise nothing.
- Only `Minecraft189LayerCache` reads `InputGeneration`. Counting on 1.21.10 too is harmless.
- In single player the server calls the same jump method for its own copy of the player, on both versions. Only 1.8.9's attack hook also runs on the server. 1.21.10's is client code.
- `EventManager` prints a listener's failure and carries on. A failure in Keystrokes used to reach the game.

## Files

| File | Change |
| --- | --- |
| `CORE/event/impl/InputEvent.kt`, `PlayerJumpEvent.kt`, `ContainerCloseEvent.kt` (new) | The events |
| `CORE/input/InputGeneration.kt` | Counts from `InputEvent` |
| `CORE/mod/impl/keystrokes/KeystrokesInput.kt` | Listens instead of being called |
| `CORE/client/ArtemisClient.kt` | Registers `InputGeneration` |
| `V189/Minecraft189Input.kt`, `V12110/Minecraft12110Input.kt` | Raise `InputEvent` |
| `V189/Minecraft189Platform.kt`, `V12110/Minecraft12110Platform.kt` | Register the splash (1.8.9) and the Ender Chest trackers |
| `V189/injector/`: `EntityInjector`, `EntityLivingBaseInjector`, `GuiContainerInjector` | Raise events |
| `V12110/injector/`: `MultiPlayerGameModeInjector`, `LivingEntityInjector`, `AbstractContainerScreenInjector` | Raise events |
| `.cache/hooks/`, `.cache/game/` | Throwaway tools from earlier stages. Never committed |

---

### Task 1: Baseline

Copy `.cache/hooks/`, `.cache/game/` (without `runs/`), `.cache/minecraft/` and `.cache/vanilla12110/` from the stage 2 worktree. Update the worktree path at the top of `game/run.sh` and `game/runj.sh`.

**Interfaces:**
- Produces: `.cache/hooks/before3/`, and `.cache/game/before3/` with each script's output.

- [x] **Step 1:** Run `sh .cache/hooks/tool/checkpoint.sh before3 before3`. Expected: `45 checked, 0 failed` and `34 checked, 0 failed`.
- [x] **Step 2:** Add these commands to both game probes. They read state and add no behaviour.
  - `cps`: Attack and Use counts, and `InputGeneration.current`.
  - `bind <action> <code>`: rebinds Attack or Use through the game's own settings, with 0 for unbound.
  - `search`: the text in the Modules search field.
  - `splash`, on 1.8.9 only: whether `Minecraft189Splash.animation` is set.
- [x] **Step 3:** Write `189input.script` and `12110input.script`. Print `cps` after each step:

| Step | Expected |
| --- | --- |
| Three left clicks, then two right clicks | Attack 3, Use 2 |
| Hold left for 1.5 s | Attack counts it once, then 0 |
| Bind Attack to `KEY_R`, press R twice | Attack 2 |
| Hold R, with five repeats | Attack 1. On 1.8.9 the generation rises by 2, for press and release |
| Unbind Attack, press a key with no code | Attack 0 |
| Move the mouse and turn the wheel | Nothing changes |
| Open Modules, type `cps` in the search field | `search` prints `cps`, each letter once |

- [x] **Step 4:** Write `189splash.script` three times: no input, a key, and a mouse button, each sent on the first frame after startup. Print `splash` and the open screen just after and 200 ms later. Expected: without input the splash is still ending, and with either input it ends sooner. The title screen stays open.
- [x] **Step 5:** Run the input, splash and stage 1 `world` scripts on the unchanged build and keep the output. Expected: the tables above, the jump tile lit only after the jump, a reach after the attack, and the chest's diamonds after closing. If the unchanged build does something else, the script is wrong. Fix it before going on.

---

### Task 2: Input

**Files:**
- Create: `CORE/event/impl/InputEvent.kt`
- Modify: `CORE/input/InputGeneration.kt`, `CORE/mod/impl/keystrokes/KeystrokesInput.kt`, `CORE/client/ArtemisClient.kt`, `V189/Minecraft189Input.kt`, `V189/Minecraft189Platform.kt`, `V12110/Minecraft12110Input.kt`
- Check: `.cache/hooks/probe/EventProbe.java`, run by `.cache/hooks/probe/run.sh`

**Interfaces:**
- Produces:

```kotlin
class InputEvent(val code: Int, val action: Action) : Event() {
	constructor(code: Int, down: Boolean, repeat: Boolean)
	enum class Action { PRESS, REPEAT, RELEASE }
}
```

  `code` is the number settings use: an LWJGL 2 key code, a mouse button minus 100, or 0 for an unknown key. `InputGeneration` gains `fun registerEvents()`, and `bump` becomes private.

- [x] **Step 1:** Write `EventProbe.java` and add it to `run.sh`. It calls `InputGeneration.registerEvents()` once, raises events, and checks how far `current` moves:

| Event | Moves by |
| --- | --- |
| `(19, PRESS)`, `(19, RELEASE)`, `(-100, PRESS)`, `(-100, RELEASE)` | 1 each |
| `(19, REPEAT)` | 0 |
| `(0, PRESS)`, `(0, RELEASE)` | 0 |
| `(19, PRESS)` after registering another listener that throws | 1 |

  It also builds a `KeystrokesInputState` with Attack on code 0 and checks that `press(0)` leaves `cps` at 0, and with Attack on -100 that `press(-100)` makes it 1.
- [x] **Step 2:** Run it. Expected: it does not compile, because `InputEvent` does not exist.
- [x] **Step 3:** Add `InputEvent`. `InputGeneration` counts every event except repeats and code 0. Call its `registerEvents` in `ArtemisClient.registerClientFeatures`, next to the others.
- [x] **Step 4:** In `KeystrokesInput.registerEvents`, register an `InputEvent` listener that passes presses to `state.press(code)`. Remove `KeystrokesInput.press` and the `repeat` parameter of `KeystrokesInputState.press`, which keeps ignoring code 0.
- [x] **Step 5:** Raise the event in `Minecraft189Input`, and remove its calls to `InputGeneration`, `KeystrokesInput` and `Minecraft189Splash`.
  - `nextMouseEvent`: only when the button is 0 or more, with `button - 100`.
  - `nextKeyboardEvent`: for every key event. The action is `RELEASE` when the key state is false, `REPEAT` when `isRepeatEvent`, and otherwise `PRESS`.
- [x] **Step 6:** In `Minecraft189Platform`'s `init`, register an `InputEvent` listener that calls `Minecraft189Splash.dismiss()` unless the action is `RELEASE`.
- [x] **Step 7:** Raise the event in `Minecraft12110Input.keyPressed` and `buttonPressed`, for GLFW press, repeat and release. Buttons outside 0 to 7 raise nothing. `isRepeating` and `isLeftHeld` stay, and are set before the event is raised.
- [x] **Step 8:** Run `EventProbe` again. Expected: every check passes.
- [x] **Step 9:** Checkpoint `input`.

---

### Task 3: Jumps, attacks and containers

**Files:**
- Create: `CORE/event/impl/PlayerJumpEvent.kt`, `CORE/event/impl/ContainerCloseEvent.kt`
- Modify: `CORE/mod/impl/keystrokes/KeystrokesInput.kt`, both platforms, and the six injectors in the file table

**Interfaces:**
- Produces:

```kotlin
class PlayerJumpEvent(val entity: Any?) : Event()
class ContainerCloseEvent(val screen: Any) : Event()
```

- [x] **Step 1:** `KeystrokesInput.onJump` becomes private and is registered for `PlayerJumpEvent` in `registerEvents`. It keeps comparing the entity with `clientPlayer`, because mobs raise the event too.
- [x] **Step 2:** `EntityLivingBaseInjector.onJump` and `LivingEntityInjector.jump` raise `PlayerJumpEvent(entity)`. They stay at `RETURN` on 1.8.9 and `HEAD` on 1.21.10.
- [x] **Step 3:** `EntityInjector.onHitByEntity` and `MultiPlayerGameModeInjector.attack` always raise `PlayerAttackEvent(victim, attacker)`. Remove their `ModRegistry` and `ReachDistanceHud` imports. `ReachDistanceHud` compares the attacker with `!==`. With `!=` it accepted the server's copy of the player, which has the same entity id.
- [x] **Step 4:** `GuiContainerInjector.onClose` and `AbstractContainerScreenInjector.containerClosed` raise `ContainerCloseEvent(screen)`. Each platform's `init` registers its tracker's `onClose(it.screen)` beside the two listeners already there.
- [x] **Step 5:** Run `grep -rnE 'KeystrokesInput|ReachDistanceHud|InputGeneration|EnderChestTracker\.onClose' versions/*/src --include='*.kt'`. Expected: only `Minecraft189LayerCache` reading `InputGeneration.current`, and the two platforms calling `onClose`.
- [x] **Step 6:** Checkpoint `events`.

---

### Task 4: Behaviour and docs

**Files:**
- Modify: `docs/ARCHITECTURE.md`, `docs/MULTIVERSION.md`, `docs/OPTIMIZATIONS.md`, `docs/VALIDATION.md`, the spec

- [x] **Step 1:** Run the input, splash and `world` scripts on the new build, on both versions. Expected: the same results as Task 1, and no new `[Artemis]`, verification or mapping error in the logs.
- [x] **Step 2:** In the probe build only, print the thread and entity of each jump and attack event in a single-player world. Attack a pig, then jump. Expected: the jump also arrives from the server thread, with a different entity, and on 1.8.9 so does the attack. The jump tile and reach react only to the local player's. Slimes are no use here, because they override jumping and never reach the hook.
- [x] **Step 3:** Open an Ender Chest, leave the world with it open, and join another. Expected: no error, and the Ender Chest HUD is empty.
- [x] **Step 4:** On 1.8.9 with HUD Caching on, press and release a key in a world. Expected: Keystrokes changes on the next frame, not after the cache interval.
- [x] **Step 5:** Run the stage 1 `play` script and `12110menus`, which holds Enter to delete a server. Expected: one connection per play click, and one server deleted.
- [x] **Step 6:** Count injectors and lines. Expected: 45 and 34 patched classes, and no more than 6,737 and 3,656 lines. If either version has more, stop and tell the user: the design counts that as a failure.
- [x] **Step 7:** Update the docs.
  - `docs/ARCHITECTURE.md`, "Events": the rule that a hook which reports raises an event, and one which asks calls a `core` function. List the four events with who listens. Say that jump events, and on 1.8.9 attack events, also come from other entities and from the server thread in single player, so listeners must compare the entity with `clientPlayer`. Say why `KeyPressEvent` is separate.
  - `docs/MULTIVERSION.md`: the rows for `keyPress`, `onButton`, `jumpFromGround`, `attack` and `removed`, and the 1.8.9 input and splash notes, name the events. Add to the steps for a new version that these four events must be raised.
  - `docs/OPTIMIZATIONS.md`, HUD caching: `InputGeneration` counts from `InputEvent`, not in `Minecraft189Input`.
  - `docs/VALIDATION.md`: a row with what was and was not checked. All input is simulated, so list a physical keyboard and mouse as not checked.
  - The spec: link this plan in the status line, and remove `character` from the `InputEvent` row.
- [x] **Step 8:** Confirm that no probe is left in the sources, run the checkpoint once more as `stage3`, and copy the evidence to `.cache/hook-points/stage3/` in the main checkout. Run `graphify update .` there once this code is merged.
