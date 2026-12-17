# Optimizations

`OptimizationsMod` (`core/.../mod/impl/optimizations/`) is the single home for performance and
rendering reductions. Its id, `Optimizations`, is also its settings filename and predates the
rename from `ChatOptimizationsMod`, so existing settings still load.

## Structure

- Each optimisation is one settings section in the mod. The mod class holds settings and their
  clamped, gated views only (`entityCullingActive`, `shouldDrawTextShadow`, ...).
- A feature applies only while both the mod's `enabled` toggle and its own setting are on, so
  disabling the mod restores vanilla everywhere.
- Engines that act on the settings (threads, caches) live beside the mod in their own files, not
  in the mod class. Native patches stay in each version's `injector/` and read the gated views.
- A control that one version cannot support declares `supportedVersions`, as Chat Background does.

## Sections

| Section | Settings | 1.8.9 | 1.21.10 |
| --- | --- | --- | --- |
| Chat | Chat Background, Chat Text Shadow | Both | Chat Text Shadow (background is vanilla's Text Background Opacity) |
| Entity Culling | Entity Culling, Block Entities, Tracing Distance (32-128, default 128), Nametags Through Walls | All four | All four |

## Entity Culling

Skips drawing entities and block entities that solid blocks hide from the camera. Settings are
shown only on versions listed in `OptimizationsMod.ENTITY_CULLING_VERSIONS`.

### Core (`mod/impl/optimizations/culling/`)

- `CullingEngine` traces on one daemon thread, at most every 10 ms, using the voxel ray tracer in
  `culling/occlusion/`. That is a Kotlin port of
  [LogisticsCraft/OcclusionCulling](https://github.com/LogisticsCraft/OcclusionCulling) (MIT) at
  commit `b3b6fdd`, and its license ships as `META-INF/licenses/OcclusionCulling-LICENSE.txt`.
  tr7zw/EntityCulling (tr7zw Protective License) and the 1.8.9 port (All Rights Reserved) are
  design references only: no code from them is used.
- The port must answer exactly as the original does, including its float rounding of the first
  step distance and its tie-breaking towards Z. `OcclusionCullingInstanceTest` replays 500 seeded
  scenes against results recorded from the original (`core/src/test/resources/occlusion/`).
  Before the original was removed, a direct comparison over 20,000 scenes (1.2 million boxes) found
  no differences and equal speed. Re-record the results from the original commit if the scenario
  rules in the test change.
- The render thread offers a `CullingSnapshot` (camera, distance, opaque handles and boxes, and a
  `CullingWorld` for block reads) whenever `wantsSnapshot()` is true. The worker publishes an
  identity set of hidden handles; gates call `isCulled`.
- Fail-open rules: boxes over 32 blocks on any axis, non-finite boxes, and boxes outside the
  tracer's range are never culled; failed block reads are transparent; a failed pass clears all
  results. With no snapshot for one second (no world, or culling off), results are cleared.
- The tracer's cache is `(2 * distance)^3 / 4` bytes, which is why the distance is capped at 128.

### 1.8.9

- `RenderGlobal.renderEntities` HEAD: `Minecraft189EntityCulling.beforeEntities` reads OptiFine's
  `Shaders.isShadowPass` (reflectively, if present), then builds a snapshot from
  `loadedEntityList` and, with Block Entities on, every `loadedTileEntityList` entry that has a
  special renderer. The camera is `ActiveRenderInfo.projectViewFromEntity`, so third person traces
  from the real camera.
- `RenderManager.shouldRender`, before every return: vanilla's answer AND not culled.
- `TileEntityRendererDispatcher.renderTileEntity` HEAD: return when culled. Items and inventories
  use `renderTileEntityAt` directly and are unaffected.
- Never culled: the camera entity, what it rides or is ridden by, entities with
  `ignoreFrustumCheck`, beacons (their beam), and anything during the shadow pass. With Nametags
  Through Walls on (and Nametags' Hide All off), players and entities with an always-visible custom
  name are not culled, so their labels still show through walls as in vanilla.
- Block-entity boxes get one block of margin for double chests, banners and moving pistons.
- Block reads happen off the game thread through `WorldClient.getChunkFromChunkCoords` and
  `Chunk.getBlock`. The tracer treats an unloaded chunk as blocking.

### 1.21.10

Same core engine. Candidates are recorded while vanilla visits them rather than read from the
level's lists, because `EntityRenderer.getBoundingBoxForCulling` is protected and several renderers
(living entities with a dragon head, minecarts, sniffers, happy ghasts) widen it. Only objects
vanilla would otherwise extract are traced.

- `LevelRenderer.extractVisibleEntities` HEAD: `Minecraft12110EntityCulling.beginFrame` opens a
  snapshot when `wantsSnapshot()` is true. The camera is `Camera.getPosition()` of the camera passed
  in, so third person traces from the real camera. Culling off, no level or a spectator player
  clears the results and bypasses every gate for the frame.
- `EntityRenderer.shouldRender`, right after the entity's own `getBoundingBoxForCulling` call and
  before vanilla inflates it by 0.5 for the frustum: the entity and that box join the open snapshot.
  Entities that return earlier (beyond `Entity.shouldRender`'s distance, or a renderer whose
  `affectedByCulling` is false: ender dragon, lightning, fishing hook, displays with no culling
  size) are never candidates. The leash holder's box, read later in the method, is untouched.
- `EntityRenderDispatcher.shouldRender`, before every return: vanilla's answer AND not culled.
  Overrides that add paths beyond the box (guardian beams, end crystal beams, shulker teleports)
  still pass through this gate, so beam-carrying entities are excluded from the snapshot instead.
  A shulker mid-teleport is traced at its new box, so its short slide can be hidden if that box is.
  A culled entity is never extracted, so no render state or nametag is submitted for it that frame.
- `BlockEntityRenderDispatcher.tryExtractRenderState` HEAD: records the block entity (with one block
  of margin) and returns vanilla's own `null` when culled. Renderers with `shouldRenderOffScreen()`
  (beacons, end gateways, structure and test blocks) are never candidates.
- `LevelRenderer.extractVisibleBlockEntities` RETURN: the snapshot is submitted.
- Never culled: the camera entity and anything in its vehicle chain (`hasIndirectPassenger` both
  ways), entities that appear glowing (`Minecraft.shouldEntityAppearGlowing`, including the
  spectator highlight key), guardians with an active attack target, end crystals with a beam target,
  leashed entities, and with Nametags Through Walls on (and Nametags' Hide All off) players and
  entities whose custom name is always shown (`Entity.shouldShowName`).
- Block reads happen off the render thread through `ClientChunkCache.getChunk(x, z, FULL, false)`
  (null when not loaded, which the tracer treats as blocking) and `LevelChunk.getBlockState`.
  Opaque full cube is `BlockState.isSolidRender()` (can occlude and a full-block occlusion shape),
  vanilla's own face-culling test. Heights outside the level's min and max Y are transparent.
