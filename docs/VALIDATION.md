# Manual verification and limitations

A build packages the client JAR but does not launch Minecraft. The LaunchWrapper and injector cutover has not been verified in a native Minecraft session. Only Minecraft 1.8.9 is implemented.

## Launch the packaged client

Follow the [standalone runtime instructions](../README.md). Supply x64 Java 8 and run:

- `./gradlew runClient` with a trusted OptiFine JAR. LaunchWrapper runs `OptiFineTweaker` before `ArtemisTweaker`.
- `./gradlew runClient -PvanillaClient=true` with `ArtemisTweaker` alone. This diagnostic mode does not establish OptiFine compatibility.

Use neither a Java agent nor legacy agent arguments. Check that the splash appears, shows `Minecraft 1.8.9`, and hands off to a normally rendered main menu in both modes. Repeat with the light theme and reduced motion described in [LOADING_SCREEN.md](LOADING_SCREEN.md). A later resource-pack reload should not reopen the splash.

## Check built-in-only startup

The mod catalogue should show the packaged configurable mods in their existing display order. Toggle a mod in the catalogue, change a value in its settings screen, and move a HUD element in the editor. Restart and confirm all three changes are restored from the existing settings files.

## Check native hooks and shared settings

- Open a local world and check the main menu, native controls (including slider drag and release), Right Shift catalogue, settings, and HUD editor. Verify HUD drag and resize at different GUI scales. Review the launch log for mapping, transformation and linkage errors.
- In the same session, toggle FOV, Item Physics, Legacy Animations, Nametags and relevant Optimizations options. Check that changes take effect without restarting. With the relevant mod disabled or absent, compare against vanilla behaviour. Check unrelated behaviour on the same target class too.
- Check deliberate overrides separately. For Nametags, compare F1 visibility with each entity-type option off and on, and verify that ordinary team, sneaking and invisibility rules still apply. Check the permanent mouse-delay correction independently of the mod toggles.
- Hit an entity while observing the Reach HUD, then switch worlds. Confirm that hooks affecting HUD state use the current world and registry rather than keeping stale state. Restart once to confirm settings restore correctly.
- For additional feature-specific checks, see [Armour HUD](ARMOR_HUD.md), [FPS HUD](FPS_HUD.md), [Keystrokes HUD](KEYSTROKES_HUD.md), [Latency HUD](LATENCY_HUD.md) and [Resource Pack HUD](RESOURCE_PACK_HUD.md).

## Known limitations

- Earlier offline sessions hit a null-pointer exception in `NetworkLatencyAccess.getClientPing` when player or network data was unavailable. The Ping HUD now reads null-safe connection context and explicit single-player values directly from `GameObservations`. Include offline play when verifying latency behaviour.
- The former agent path had an intermittent cold-start ASM class-loading/retransformation deadlock. The new path does not retransform loaded classes, but native cold-start behaviour still needs verification.
- macOS uses an OptiFine window compatibility patch, with OptiFine-specific fullscreen resolution overrides disabled. Apple Silicon requires Rosetta and x64 Java 8 for the bundled legacy Intel natives.
- Runtime preparation uses Mojang's legacy libraries rather than a modern launcher's patched replacements. The launch task applies Mojang's Log4j configuration and mitigation property. The offline development identity does not establish authenticated multiplayer compatibility.
