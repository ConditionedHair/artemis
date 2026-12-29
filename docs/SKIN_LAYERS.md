# 3D Skin Layers

Raises the outer layer of player skins, so hats, jackets, sleeves and trousers have visible edges
instead of floating as a flat shell. Independent implementation. Only the settings and distance
limit of Lunar Client's `Skins3d` were read as a reference, and no source is copied from it or
from other skin layer mods.

Open Right Shift, choose Mods, then enable **3D Skin Layers**. The mod is off by default.

## Controls

- **Hat**, **Jacket**, **Sleeves**, **Trousers** raise that part of the skin.
- **Player Heads** raises the hat layer of player heads: placed, worn and as items. Mob heads stay flat.
- **Show on Others** raises other players' skins as well as yours.
- **Distance** (8 to 64 blocks, default 24) is how far away layers are raised.

Whatever is not raised keeps vanilla's flat layer. Minecraft's own Skin Customization toggles still
apply.

## Implementation

The cost of raised layers is mostly face count, so the mesh is small and no draw is added.

- `SkinMask` keeps one bit per skin pixel, set where the pixel passes the alpha test. It is read once,
  when the skin loads.
- `SkinMeshBuilder` emits vanilla's own outer face for each side with visible pixels, then one wall
  for each straight run of exposed pixel edges, reaching down to the base skin.
  Minecraft's 18 built-in 1.21.10 skins need 24 to 114 quads per player. One cube per pixel would need
  168 to 3,408, and vanilla's flat layer uses up to 36.
- `SkinCache` keeps the meshes of the 1,024 most recently used skins and rebuilds one if its skin
  is loaded again.
- The mesh replaces vanilla's overlay part inside the same model, so pose, sneaking, hurt flash,
  outline, lighting and texture all come from vanilla.
- **1.8.9:** `SkinLayerRenderer` takes the overlay's place in `ModelPlayer` and in the skull model,
  and calls a display list per skin and part. A part with no visible pixels is skipped entirely.
- **1.21.10:** `SkinLayerCube` replaces the overlay cube when a model is baked, and is recognised by
  its geometry and texture coordinates. It writes the mesh into vanilla's vertex buffer and leaves out
  walls facing away from the camera. The inventory preview has no perspective, so there it writes them all.

## Verification

Checked in-game from 2026-12-27 to 2026-12-28 on macOS arm64, in single-player with client-side test
players wearing Minecraft's built-in skins. Screenshots, logs and scripts are under `.cache/skin-layers/run/`.

- **Both versions:** standing, turned and sneaking players, hurt flash, your own player in third
  person, the inventory preview, the first-person sleeve, placed player heads beside a flat zombie head,
  a head held in hand, mod on and off, Hat off, and the flat layer returning beyond Distance.
- **1.21.10:** a glowing outline, and capture of a skin through the download path.
- **Mesh:** a temporary harness compared 1,908 parts, from 18 built-in skins and 200 random ones, with
  vanilla 1.8.9's box geometry, texture coordinates and winding. It found no missing, stray or duplicate walls.

Median frame time with 100 players in view, alternating off and on:

| Version | Off | On |
| --- | --- | --- |
| 1.8.9 (500 frames each) | 5.56, 5.53, 5.48 ms | 5.47, 4.02, 4.59 ms |
| 1.21.10 (250 frames each) | 10.06, 9.94, 10.07 ms | 10.16, 10.31, 10.43 ms |

1.8.9 can be faster than vanilla because empty parts are skipped. 1.21.10 pays 0.1 to 0.4 ms for the
extra walls. Earlier 1.21.10 runs on a busy machine jumped to 35 ms, including with the mod never
enabled, so they are left out. Lunar Client was not measured.

Not checked: other players on a server, worn heads, legacy 64x32 skins, the Skin Customization
toggles and resource reloads.

## Limitations

- HD skins, larger than 64x64, keep vanilla's flat layer.
- On 1.8.9 only downloaded skins are raised. The built-in Steve and Alex have no outer layer, but a
  resource pack that adds one keeps it flat.
