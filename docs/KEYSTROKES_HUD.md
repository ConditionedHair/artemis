# Keystrokes HUD

Keystrokes follows Minecraft's movement, jump, attack, use, sprint and sneak bindings, including keyboard-to-mouse rebindings. Raw held input remains visible while chat or other screens are open. Unbound controls display `NONE` and never light up.

## Layout and appearance

Defaults follow Evergreen: Movement, Spacebar and Mouse rows, 16-pixel square keys, 2-pixel gaps and 4-pixel corners. Idle keys have white text on black backgrounds at alpha 128. Pressed keys have black text on opaque white backgrounds. Background fades take 75 ms in/out, while text changes immediately. The spacebar is 11 pixels high with an 11-pixel line. Existing saved appearance settings are preserved. See [HUD_APPEARANCE.md](HUD_APPEARANCE.md).

The Rows control toggles Movement, Spacebar, Mouse, Sprint and Sneak independently. Use Up/Down to reorder them. Movement is a two-line block. Other rows span the same width, with Mouse split into two tiles. All rows can be switched off to hide the HUD.

Options include movement arrows, key spacing and corner radius, spacebar height and line width/thickness. The spacebar uses a drawn line instead of font-dependent hyphens. Radius and line dimensions are clamped to fit their tiles. Text/background colours, alpha and chroma are separately configurable for pressed and unpressed states.

There is no custom-key mode.

## Input and animation

- **Click Counter:** None shows the binding name, Small adds a half-size CPS subtitle, Large replaces the binding name with the count while nonzero, and Only always shows the count. Counts use a rolling one-second window of press events, not held frames or keyboard repeats. Attack/use keyboard rebindings work too.
- **Show Each Jump:** the spacebar flashes following actual local-player jumps while the jump binding is held, rather than staying lit for an entire hold. It does not infer jumps from airborne motion.
- **Per-Tick Updates:** samples physical held input once per game tick instead of polling it each render. This also works with screens open. CPS remains event-based.
- Background and text each have independent fade-in and fade-out durations. Zero means immediate. Interrupting a fade reverses it from its current colour.

New layout and fade options use new defaults when loading old configurations. Old `mode`, `fadebetween` and `fadetimemillis` values are no longer used. Existing colour/position/scale values can still be retained by the settings loader.

## Validation

Automated tests cover layout geometry, row controls, bounds, independent fades, colour interpolation, relocated-agent construction, input rebinding, CPS timing and jump detection hooks. A native Minecraft session is still needed to verify the final visual appearance and physical input end to end.
