# Startup loading screen

Artemis replaces Minecraft 1.8.9's Mojang splash with the design in
`design/loading-screen.html`: charcoal background, an elegant drawn bow,
lavender progress line, Artemis wordmark and current loading stage.
The warm-white bow and lavender arrow replace the former crescent and ring.
Editable artwork and texture generation live in `design/branding/`.

The 1.8.9 LaunchWrapper adapter registers the startup splash injectors before
Minecraft loads. `ClientStartupInjector` initializes Artemis on the game thread
at `Minecraft.run` HEAD, before the splash draws. Core composes frames and decodes
bundled assets without Minecraft, LWJGL, resource packs or the retained UI. The
1.8.9 hooks supply milestones and the version label. The LWJGL 2 renderer owns
texture upload, OpenGL state and window presentation. The font atlas requires no
runtime desktop-font initialisation.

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

On a fresh OptiFine launch, observe the splash through to the main menu. Check legibility, progress transitions and the reduced-motion mode, then confirm the menu renders normally after the splash releases its resources.
