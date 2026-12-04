# Potions HUD

The Potions HUD offers core controls inspired by [EvergreenHUD's potion HUD](https://github.com/Polyfrost/EvergreenHUD/tree/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/potion), implemented with Artemis's own settings, layout and renderer. It does not depend on OneConfig or PolyCompose, and does not include per-effect/category overrides.

## Controls

- Full (icon beside two text lines), Single Line, or Stacked (icon above text) layout.
- Vertical/horizontal lists, left/centre/right text alignment, effect spacing and icon spacing.
- Native order, name (case-insensitive), shortest duration, highest amplifier, beneficial first or nonambient first sorting, with optional reversal. Ties retain their input order. Permanent effects sort last by duration.
- Independent icon, name, duration and amplifier visibility. Missing vanilla status icons do not create invalid texture regions.
- Roman or Arabic amplifier levels, including levels above III. Custom names accept `#effect`, with original/upper/lower case and independent bold/italic/underline name and duration formatting.
- Independent icon/name/duration blinking below a configurable remaining-duration threshold. Blinking is off by default, does not change bounds and is suppressed in the editor.
- Global beneficial/harmful, ambient/nonambient and finite/permanent filters. Minecraft 1.8.9 uses its harmful flag for the beneficial/harmful split and its maximum-duration flag for permanent effects (`**:**`).
- Existing background, name and duration colour, opacity and chroma controls.

Defaults use a vertical icon/two-line appearance with two-pixel effect spacing, three-pixel icon/text spacing and a one-pixel text-line gap (21-pixel row pitch with the vanilla nine-pixel font). There is no asymmetric outer padding. Text is white, with a black background at alpha 128 and four-pixel corners. Existing `PotionDisplay` settings, position and scale remain compatible, with new keys merged into older configurations and saved values preserved. See [HUD_APPEARANCE.md](HUD_APPEARANCE.md).

## HUD editor

When no effects are active, the editor displays static Speed I, Strength II and Poison I samples, using Minecraft's localised names and vanilla icons. They are values for rendering only, never effects applied to the player. Real effects always take precedence. Filtering all real effects out does not create dummy effects. Filters and visibility controls apply equally to dummy effects, so disabling all components or matching effects can still leave the HUD empty.

Outside the editor an empty list has zero bounds and draws nothing. Preview selection happens before overlay measurement, allowing an empty HUD to appear on the first editor frame and disappear immediately on leaving it. Preview needs no `beginRender` initialisation and safely handles an absent player.

## Implementation and verification

`PotionEffectAccess` snapshots the Minecraft data and draws vanilla icon regions. `PotionLayout` owns game-independent selection, filters, sorting, formatting, blinking and geometry. `PotionEffectsHud` binds those values to Artemis's controls and drawables. Measurement includes both text lines and does not depend on blinking visibility.

JUnit tests cover empty/editor transitions, real-effect precedence, filtering, amplifier formatting, sorting, all layout/direction/alignment combinations, component hiding, bounds, durations, blinking, retained custom-name edits and isolated packaged construction. Native Minecraft/OpenGL visual validation has not been performed for this change.
