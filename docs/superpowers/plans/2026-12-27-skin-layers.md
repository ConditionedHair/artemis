# 3D skin layers implementation plan

**Goal:** Raised skin layers on both versions, drawn as a small cached mesh in place of vanilla's flat overlay.

**Spec:** `docs/superpowers/specs/2026-12-27-skin-layers-design.md`

## Global Constraints

- No code comments, no unit tests in the repository, no commits.
- Core has no Minecraft types. With the mod off, vanilla's own drawing code runs.

## Review Focus

- A pixel at the edge of a box side whose neighbour is on another side: exactly one side makes the wall.
- A skin that finishes loading after its player is first drawn: flat, then raised, with no restart.
- Another model drawn straight after a player: it must not inherit that player's mesh.
- Zombie heads share the player head model: they stay flat.
- Many different skins: 1.8.9 display lists are released.

### Task 1: Core (`mod/impl/skinlayers/`)

- [x] `SkinBox`: the nine overlay boxes (HAT, HEAD, JACKET, wide and slim sleeves, trousers) with texture origin, size, position and growth.
- [x] `SkinMask.of(width, height, alpha: (Int, Int) -> Int): SkinMask?`: visible pixels, alpha above 25.
- [x] `SkinMesh.build(SkinMask, SkinBox): SkinMesh`: outer faces first, then walls.
- [x] `SkinCache<T>(capacity, create, release).get(key, mask): T`: least recently used entries go first, and a new mask replaces the entry.
- [x] `SkinLayersMod`: settings, `playerShown(self, distanceSquared)`, `headShown(distanceSquared)`, `partShown(box)`.
- [x] Check in `.cache/skin-layers/`: face counts match `count.py`, and every wall lies between a visible and a transparent pixel.

### Task 2: 1.8.9

- [x] `SkinLayerRenderer : ModelRenderer` draws the bound display list or falls back to vanilla.
- [x] Hooks: `ThreadDownloadImageData.setBufferedImage`, `RenderPlayer.<init>`, `RenderPlayer.setModelVisibilities`, `ModelHumanoidHead.<init>`, `TileEntitySkullRenderer.renderSkull`.

### Task 3: 1.21.10

- [x] `SkinLayerCube : ModelPart.Cube` writes the bound mesh, skipping walls that face away from the camera.
- [x] Hooks: `CubeDefinition.bake`, `ModelFeatureRenderer.renderModel`, `AvatarRenderer.renderHand`, `PlayerSkinRenderCache.playerSkinRenderType`, `SkinTextureDownloader.registerTextureInManager`, `ReloadableTexture.apply`.

### Task 4: Verify and document

- [x] `./gradlew formatKotlin build`, `patchedClient`, bytecode verification on both versions.
- [x] In-game screenshots on both versions, mod on and off.
- [x] `docs/SKIN_LAYERS.md`, README, MULTIVERSION, VALIDATION, and `graphify update .`.
