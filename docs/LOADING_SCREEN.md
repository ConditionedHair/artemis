# Startup loading screen

Artemis replaces Minecraft 1.8.9's Mojang splash with the design in
`design/loading-screen.html`: charcoal background, an elegant drawn bow,
lavender progress line, Artemis wordmark and current loading stage.
The warm-white bow and lavender arrow replace the former crescent and ring.
Editable artwork and texture generation live in `design/branding/`.

`StartupSplashTransformer` is installed synchronously in `premain`, before
Minecraft starts. It supports MCP-named and production-obfuscated classes,
independently of asynchronous module registration. The native renderer uses
LWJGL 2 and a private bundled font atlas, not Minecraft fonts, resource packs,
retained UI or runtime desktop-font initialisation.

## Progress and animation

The stages are starting Artemis, loading resources, preparing textures,
building the interface and finishing up. Percentages are weighted milestones,
not measured fractions of bytes or estimates of remaining time. A single
250 ms eased progress value drives the line and percentage. New milestones
continue from the current displayed value. Completion immediately snaps to
100%, releases the font and branding textures and hands control back to Minecraft, without
waiting for an animation or a minimum splash duration.

Cooperative resource/model/texture hooks repaint on the client render thread,
at most approximately 60 times per second. No extra GL thread is created.
Uninterrupted blocking work can pause animation until the next hook. Hooks
remain inert after startup, including later resource-pack reloads.

Default is dark. Optional JVM arguments:

- `-Dartemis.splash.theme=light`
- `-Dartemis.splash.reducedMotion=true` (snap directly to milestones)

The renderer preserves framebuffer bindings, viewport, matrices, active texture,
shader program and GL attributes without mutating Minecraft's render-state
caches. Atlas upload also preserves pixel-store and unpack-buffer state.
Rendering exceptions disable the cosmetic splash rather than fail startup.

## Font asset

`startup-font.png` and `startup-font-widths.txt` are checked-in design assets.
`tools/GenerateSplashFont.java` is an optional design-time generator using the
JDK's logical sans-serif font. Its output can vary between platforms. Neither
the generator nor system font discovery runs inside Minecraft. To regenerate:

```sh
javac -d .cache/startup-font tools/GenerateSplashFont.java
java -Djava.awt.headless=true -cp .cache/startup-font GenerateSplashFont
```

## Validation

Automated coverage includes real named/obfuscated client transformations,
operand-stack verification, hook ordering and scope, repeat transformations,
packaged hooks and assets, milestone progression, interrupted transitions,
reduced motion and immediate completion.

Historical validation of the former crescent/ring design: local Java 8/x64 LWJGL 2 probes rendered both themes, checked pixels and unusual
GL-state restoration, and completed without errors after switching to the
bundled atlas. A pixel assertion reproduced the original free-running dot's
misalignment, then passed with the dot fixed to the ring endpoint. Two native
OptiFine client launches exercised the initial implementation, including a
captured loading screen and rendered main menu. The subsequent dot correction
was validated by native pixel probes, not a further full-client launch.
