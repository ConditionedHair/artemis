# Mouse Strokes HUD

Enable **Mouse Strokes** in the mod catalogue. It has a dedicated mouse-and-motion-trails icon and the stable settings ID `MouseStrokesDisplay`. Like other built-ins, it is disabled by default. Move and scale it in the HUD editor.

This is an original Artemis implementation inspired by [EvergreenHUD's Mouse Strokes](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/mouse/MouseStrokesHud.kt), not a port of its GPL-licensed source or a OneConfig/Compose dependency.

## Controls

- **Style:** Dot follows movement, Snake leaves a fading, round-stamped trail.
- **Raw Mouse Input:** off follows player yaw/pitch, on follows physical mouse counts captured after Minecraft reads them. Raw mode does not consume input or depend on camera pitch limits. Counts and degrees have different units, so adjust sensitivity/range when switching.
- **Sensitivity / Movement Range:** increase sensitivity or reduce range for more movement. The indicator springs back towards the centre when movement stops.
- **HUD Size:** square design-space size, separate from normal editor scaling.
- **Snake Length:** trail lifetime from 100–3000 ms.
- **Dot / Middle Dot / Snake Head Radius:** percentage of HUD size. Snake thickness is a percentage of size, not radius.
- **Draw Middle Dot / Draw Snake Head:** independently toggle the centre reference and trail head.
- **Colours:** background, moving dot/trail, centre dot and head each support opacity and chroma. Background corner radius uses the standard HUD surface.

The editor displays representative dot/trail content without reading game input. Gameplay sampling resets on menus, lost focus, changed player/world/session, input-mode changes, and long render gaps. Camera yaw wraps across ±180°. A bounded history is sampled at up to 60 Hz while movement and centre-return decay update each rendered frame. Trail geometry is capped at 512 circles and submitted in one native batch, with transparent circles omitted. The moving dot/head stay within square HUD bounds.

## Implementation

- `mod/impl/mousestrokes/MouseStrokesHud.kt`: settings, preview and rendering.
- `mod/impl/mousestrokes/MouseStrokesState.kt`: game-free motion/decay/history.
- `mod/impl/mousestrokes/MouseMotionAccess.kt`: guarded live input sampling and continuity identity.
- `mod/impl/mousestrokes/MouseMotionInput.kt`: non-consuming cumulative physical deltas.
- `platform/minecraft189/transform/MouseMotionTransformer.kt`: readable `MouseHelper.mouseXYChange` return hook.
- `design/icons/mouse-strokes.svg`: editable catalogue icon source.

Unit coverage includes wraparound, decay, clamping, history expiry/cap, reset conditions, preview rendering/bounds, independent toggles, icon mapping, raw input accounting and named/obfuscated game hook bytecode. Native Minecraft/OpenGL interaction still needs in-game validation.
