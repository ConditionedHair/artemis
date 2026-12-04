# Verification and limitations

## Automated verification

```sh
./gradlew clean build
python3 -m unittest discover -s tools -p 'test_prepare_client.py'
```

`build` includes JUnit behaviour and packaged-artifact tests, real `-javaagent`
smoke startup, and Kotlin formatting. Tests cover settings serialization,
rendering abstractions, external Java interoperability, hooks, game-member
linkage and JVM verification. They do not open Minecraft or exercise OpenGL.
The optional `-Pjava8Home=/path/to/java8` runs tests and smoke checks on Java 8
while Gradle still uses JDK 17+.

The typed event-system refactor passed all 176 JUnit tests, agent smoke startup
and Kotlin formatting on the default JDK and with Java 8 test/smoke runtimes.
Fourteen event tests cover exact-type dispatch, ordering, subscriptions, owner
removal, snapshot/reentrant/concurrent mutation, failure isolation, injected
entry-point delivery and transformer listener cleanup. Native Minecraft startup
and gameplay have not been revalidated for this refactor.

The keystrokes expansion passed all 195 JUnit tests, agent smoke startup and
Kotlin formatting on the default JDK, plus a Java 8 test/smoke rerun. Coverage
includes real-client bytecode hooks for gameplay/menu mouse and keyboard queues and jumping,
row controls and geometry, fade timing, CPS expiry/rebinding and isolated agent
construction. Native Minecraft input/rendering has not been revalidated.

The core potion HUD adaptation passed all 215 JUnit tests, agent smoke startup
and Kotlin formatting on the default JDK, plus a Java 8 test/smoke rerun.
Coverage includes layout bounds, sorting/filtering, formatting and blinking,
legacy configuration merging, editor-only dummy selection, overlay preview
entry/exit ordering, chroma formatting and empty-HUD resize safety.
See [POTIONS_HUD.md](POTIONS_HUD.md). Native potion rendering has not been validated.

Runtime preparation tests use local fixtures and mock downloads. For the real
OS-specific runtime, run `./gradlew prepareClientRuntime`, then supply trusted
OptiFine and x64 Java 8 and use `./gradlew runClient`.

## Native validation

Previous local OptiFine 1.8.9 sessions reached the main menu, a local world,
the retained catalogue/settings screens and equipped armour rendering in
horizontal Custom and Vanilla styles. This is not exhaustive compatibility
coverage. Resource-pack replacements, every armour/text/count mode and all
external UI integrations still need interactive validation. FPS statistics
have automated coverage but have not had a dedicated native interaction pass.
The expanded keystrokes HUD also has automated coverage but has not yet had
native visual/input validation. See [KEYSTROKES_HUD.md](KEYSTROKES_HUD.md).

## Known issues

- Offline/single-player latency HUD updates can throw a null-pointer exception
  in `NetworkLatencyAccess.getClientPing` when network/player info is absent.
- An intermittent cold-start ASM class-loading/retransformation deadlock has
  occurred before the game window opens. Successful later launches do not
  establish that it is fixed.
- macOS uses an OptiFine window compatibility patch. OptiFine-specific
  fullscreen resolution overrides are disabled there. Apple Silicon requires
  Rosetta and x64 Java 8 for the bundled legacy Intel natives.
- Runtime preparation uses Mojang's legacy library versions, not a modern
  security-patched launcher's replacements. The launch task applies Mojang's
  Log4j logging configuration and mitigation property. Do not treat the
  development offline identity as authenticated multiplayer.

Historical agent transcripts, screenshots, source backups and reconstruction
notes are not build inputs and are not part of the repository.
