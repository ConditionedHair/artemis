# Nametags

An independent Artemis implementation of the features advertised by
[PolyNametag](https://github.com/Polyfrost/PolyNametag), not a bundled copy or
an adaptation of its GPL implementation. No Fabric, Ornithe or OneConfig is required.

Open Right Shift, choose Mods, then enable **Nametags** and open its settings.
The module is disabled by default, leaving Minecraft's original nametag path active.

## Controls

- **Show Own Nametag** enables your label in third-person views.
- **Show in Inventory** independently enables your inventory model's label.
- **Hide All Nametags** suppresses labels while this module is enabled.
- **Scale** ranges from 25% to 100%. **Vertical Offset** moves labels from
  one block below to two blocks above their normal position.
- **Text Shadow** adds a shadow. **Custom Text Color** overrides name colours,
  while disabling it preserves Minecraft formatting. Text opacity remains adjustable.
- **Background** can be removed or given a custom colour, opacity, chroma,
  padding and corner radius. Padding and radius use font-pixel units.
- **Visible with F1** has independent switches for players, armour stands and
  other entities. All three are off by default.

Colour controls use the same expandable picker, opacity and chroma controls as
other Artemis modules. Settings persist under `Artemis/settings/Nametags.config`.
The vanilla team, invisibility, sneaking, distance and custom-name rules remain
eligibility boundaries. The module is cosmetic, not an unrestricted name reveal.

## Implementation and validation

Shared settings and immutable style snapshots live in `mod/impl/nametag/`.
Minecraft-specific rendering and bytecode hooks live under `platform/minecraft189/` and
`platform/minecraft12110/`. The renderer uses Minecraft's own font rather than the client menu font.

On experimental 1.21.10 the module takes every label at the name-tag submit queue, after vanilla's
eligibility has run, and paints it itself. Differences from 1.8.9 follow vanilla 1.21.10:

- The faint pass uses vanilla 1.21's half opacity rather than 1.8.9's 32/255, and a non-sneaking
  label's background is drawn only in the see-through pass, as vanilla does.
- **Custom Text Color** removes component colours but keeps bold, italic and other formatting.
- Hide All and the F1 switches also apply to labels from renderers that skip the living-entity
  check, such as named armour stands, which vanilla 1.21 shows even with F1.
- Vanilla's Text Background Opacity option no longer affects labels while the module is enabled;
  the module's Background controls replace it.

See [VALIDATION.md](VALIDATION.md) for manual checks of the vanilla path and deliberate visibility overrides.
