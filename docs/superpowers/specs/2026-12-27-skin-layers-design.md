# 3D skin layers

Status: design approved in conversation 2026-12-27, with player heads included.

## Intent

Give the hat, jacket, sleeves and trousers of a skin real depth, as Lunar Client does, at far less cost when many players are visible.

**Goals:** one `core` mod for 1.8.9 and 1.21.10, for players, the first-person arm, and placed, held, worn and inventory player heads.

**Non-goals:** a thickness slider, skins other than 64x64, and 3D layers on mobs.

**It has failed if** a crowd of players costs noticeably more than vanilla, a layer drifts from its limb, or turning the mod off does not restore vanilla exactly.

## Provenance

Only the settings and distance checks of the linked Lunar reference were read. It contains no mesh code. The mesh, hooks and settings layout are Artemis's own.

## Approaches

| Approach | Trade-off |
| --- | --- |
| **Merged mesh inside vanilla's own model part (chosen)** | Follows every pose and effect with no extra draw call. Needs a replacement part on each version |
| Separate render layer | Fewer hooks, but adds a draw per player and must repeat the hurt flash, outline and first-person cases |
| One cube per pixel | Simple, but 168 to 3,408 faces per player on Minecraft's built-in skins, against 24 to 114 |

## Mesh

- Each side of the box that has any visible pixel keeps vanilla's single outer face. The skin's transparent pixels cut its shape.
- A side wall runs from the base skin to the outer face wherever a visible pixel meets a transparent one, including around the corners of the box. Neighbouring edge pixels in a line share one wall.
- A part with no visible pixels draws nothing.
- The outer size is vanilla's, so switching to the flat layer keeps the outline.
- Meshes are built once per skin and box, on first use.

## Behaviour

- **3D Skin Layers**, Visual category, off by default.
- Toggles: Hat, Jacket, Sleeves, Trousers, Player Heads, Show on Others. All on.
- Distance: 8 to 64 blocks, default 24. Beyond it the flat layer is drawn.
- A skin that has not loaded, or is not 64x64, keeps the flat layer.
- Minecraft's own Skin Customization toggles still apply.
