# Nametags

Changes how vanilla nametags look and when they show. An independent implementation of the features
advertised by [PolyNametag](https://github.com/Polyfrost/PolyNametag), with none of its GPL code.
Off by default, which leaves Minecraft's own nametags untouched.

## Controls

- **Show Own Nametag** shows your label in third person. **Show in Inventory** shows it on your
  inventory model.
- **Hide All Nametags** hides labels while the mod is on.
- **Scale** runs from 25% to 100%. **Vertical Offset** moves labels from one block below to two above.
- **Text Shadow**, **Custom Text Color** and opacity. Without a custom colour, Minecraft's
  formatting is kept.
- **Background** can be removed, or given a colour, opacity, chroma, padding and corner radius.
- **Visible with F1** has separate switches for players, armour stands and other entities, all off.

Vanilla's team, invisibility, sneaking, distance and custom-name rules still decide who has a label.
The mod does not reveal hidden names.

## Implementation

`NametagVisibility` in `core` decides which labels show: the off state, Hide All, the F1 switches, your
own label and the inventory. Each version passes in the entity's category, whether the HUD is hidden, and
the camera and player. Entities are compared with `===`, because 1.8.9's `Entity.equals` compares ids
only and the server's copy of the player shares yours.

Settings and style snapshots are in `mod.impl.nametag`, and drawing is in each version's
`nametag` package. Labels use Minecraft's own font.

On experimental 1.21.10 the module takes every label at the name-tag submit queue, after vanilla's
eligibility has run, and paints it itself. Differences from 1.8.9 follow vanilla 1.21.10:

- The faint pass uses vanilla 1.21's half opacity rather than 1.8.9's 32/255, and a non-sneaking
  label's background is drawn only in the see-through pass, as vanilla does.
- **Custom Text Color** removes component colours but keeps bold, italic and other formatting.
- Hide All and the F1 switches also apply to labels from renderers that skip the living-entity
  check, such as named armour stands, which vanilla 1.21 shows even with F1.
- Vanilla's Text Background Opacity option no longer affects labels while the module is enabled;
  the module's Background controls replace it.

The 1.21.10 hooks, in order: `shouldShowName` changes only the `Minecraft.renderNames()` operand and
the camera-entity comparison, like 1.8.9's `canRenderName`. `extractRenderState` applies Hide All and
F1 to every renderer. `renderEntityInInventory` brackets `createRenderState` for Show in Inventory.
`Storage.add` takes each label by returning a null attachment, which is vanilla's own early exit.
`Storage.clear` and `render` clear and paint the labels taken.
