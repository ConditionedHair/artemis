# HUD appearance and proportions

Artemis follows the explicit appearance defaults in EvergreenHUD's `oneconfig` branch and its OneConfig `v1` HUD base, without adding either dependency.

## Proportions

HUD dimensions use one scale factor, `scaledWidth / 450`, on both axes. Previously height used `scaledHeight / 253.125` independently, which stretched text, items and backgrounds vertically on displays taller than 16:9 and compressed them on ultrawide displays. Width-based sizing is unchanged, and 16:9 rendering keeps its previous proportions. Positions remain relative to the actual screen, while editor bounds and anchors use the corrected dimensions.

## Appearance

- Custom backgrounds default to black with alpha 128 and a four-pixel corner radius. Background Radius is adjustable, including zero for square corners. Vanilla resource-pack backgrounds are unchanged.
- FPS, CPS, Ping and Reach use measured text width plus four-pixel padding on each edge, rather than a fixed 60-pixel minimum box. GPS uses the widest coordinate row, the same padding, and a two-pixel line gap. Long values expand their bounds instead of overflowing.
- Keystrokes defaults to Movement, Spacebar and Mouse rows, 16-pixel keys, two-pixel gaps, four-pixel corners, and an 11-pixel spacebar with an 11-pixel line. Idle backgrounds are black at alpha 128. Pressed backgrounds are opaque white with black text. Background fades take 75 ms in each direction, while text changes immediately.
- Potions defaults to two-pixel effect spacing, three-pixel icon/text spacing and a one-pixel name/duration gap. The old asymmetric outer padding is removed, matching Evergreen's unpadded base HUD. Blinking behaviour is unchanged.
- Armor's five-pixel item gaps and Inventory's 18-pixel slot pitch already match the reference and are unchanged.

This is appearance/default parity for Artemis's existing features, not a complete implementation of Evergreen's HUD system, fonts, background merging or extra features.

## Setting keys

Built-in setting keys use lower camelCase. Background settings are `backgroundColor`, `backgroundAlpha`, `backgroundChroma` and `backgroundRadius`, while text styles follow the same suffix convention, such as `fpsColor` and `nameAlpha`. Other examples include `updateRate`, `showInSinglePlayer`, `rawInput` and `snakeMs`. Single-word keys such as `enabled`, `position` and `scale` are unchanged. Mod IDs, settings filenames and text-format tokens are unchanged.

Keystroke row visibility uses `movement`, `spacebar`, `mouse`, `sprint` and `sneak`. The `rowOrder` value still stores uppercase row identifiers, for example `MOVEMENT,SPACEBAR,MOUSE,SPRINT,SNEAK`.

Loading migrates legacy lowercase keys and uppercase row-toggle keys to their declared canonical spelling before validation. If both spellings exist, the canonical value wins. Invalid values still fall back to defaults. Loading alone does not rewrite files, while the next save writes the migrated keys. Unknown settings and ambiguous extension keys are preserved. Runtime setting access is case-sensitive and uses only the declared names, so external callers must use the new spelling.

## Existing settings

Saved colours, opacity, spacing, row visibility, fades, positions and scales are not overwritten. New keys such as Background Radius are merged with defaults. Corrected proportions and measured layout apply immediately, regardless of saved settings.

To adopt the new appearance in an existing profile, adjust the relevant controls to the values above. For a complete fresh HUD configuration, close Minecraft and back up/rename only that HUD's file under `Artemis/settings/` before restarting. This also resets its enabled state, position, scale and other options, so do not remove the whole settings directory. The development client's files are under `.cache/client/Artemis/settings/`.

## Verification

Regression tests cover square dimensions at 16:9, 16:10, 4:3, ultrawide and fractional GUI sizes, scaled bottom-right anchoring, actual number-HUD measurements/content placement in both label modes, rounded/square backgrounds, keystroke geometry/defaults, potion bounds and settings preservation. Automated verification does not establish native visual parity or editor drag/resize behaviour in Minecraft.
