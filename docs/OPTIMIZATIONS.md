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
| Particles | Particle Culling | Yes | Not offered (vanilla already culls) |
| Chunk Building | Builder Threads (Auto, 1-8; default Auto), Async Nearby Rebuilds (default on) | Both | Not offered (vanilla has a worker pool and Video Settings > Chunk Builder) |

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

- `RenderGlobal.renderEntities` HEAD: `Minecraft189EntityCulling.beforeEntities` builds a snapshot from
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

## Particle Culling

Skips drawing particles outside the view frustum. Setting `particleCulling` (default on); gate
`particleCullingActive`; versions in `OptimizationsMod.PARTICLE_CULLING_VERSIONS` (1.8.9 only).
Particles still tick, collide and count towards F3's `P:` (which counts live particles, not drawn
ones); only the draw call is skipped.

### 1.8.9

Vanilla `EffectRenderer.renderParticles` and `renderLitParticles` call `EntityFX.renderParticle` for
every particle in every layer with no visibility test. `EffectRendererInjector` patches both:

- HEAD: `Minecraft189ParticleCulling.beginPass` drops the previous pass's frustum.
- The single `EntityFX.renderParticle` call, read from the layer list and cast to `EntityFX`, is
  replaced by a static callback with the same operand stack (the receiver becomes its first
  argument). The callback calls `renderParticle` itself unless the particle is off screen, so
  vanilla's crash-report try block still surrounds the draw. The injector `require`s exactly one
  such call per method and the `EntityFX` cast before it, and skips methods it already patched.
- The frustum is built lazily, at the first particle of a pass, as a vanilla `Frustum` over
  `ClippingHelperImpl.getInstance()` (which reads the current projection and modelview) positioned
  at `EntityFX.interpPosX/Y/Z`. Those are the matrices and the offset the particles are drawn
  with: `renderParticles` sets `interpPos` before its loop and `renderLitParticles` reuses it. An
  empty pass reads no GL state; a non-empty one costs two matrix reads per pass.
- A particle is culled only when its `getEntityBoundingBox()`, grown by one block on every side,
  is wholly outside that frustum. The margin covers billboard quads (vanilla's default quad is
  `0.1 * particleScale` either side, under 0.75 blocks for explosion smoke) and movement between
  the previous and current tick.
- Never culled: `EntityPickupFX` (drawn between the item and its collector), `MobAppearance` (the
  elder guardian face, drawn at the camera), `EntityLargeExplodeFX` and `EntityFirework.OverlayFX`
  (quads wider than the margin).
- Fail-open rules: the mod or setting off, a missing `OptimizationsMod`, a null or non-finite box,
  or any failure building the frustum (which disables culling for the rest of that pass) draws the
  particle as vanilla would.

### 1.21.10

Not offered. Vanilla `QuadParticleGroup.extractRenderState(Frustum, Camera, float)` already tests
each `SingleQuadParticle` with `Frustum.pointInFrustum(x, y, z)` before extracting it (checked in
the 1.21.10 client bytecode), so there is nothing to add.

## Chunk Building

Speeds up terrain section compiles. Settings `chunkBuilderThreads` (a choice: 0 is Auto, otherwise
1-8) and `asyncNearbyRebuilds` (default on); gates `chunkBuilderThreadCount` and
`asyncNearbyRebuildsActive`; versions in `OptimizationsMod.CHUNK_BUILDING_VERSIONS` (1.8.9 only).
Written from vanilla's bytecode, not ported from another mod.

### Builder threads (1.8.9)

Vanilla `ChunkRenderDispatcher.<init>` starts exactly two `ChunkRenderWorker` threads and fills a
free-buffer queue (`Queues.newArrayBlockingQueue(5)`) with five `RegionRenderCacheBuilder`s: one per
worker plus three that hold compiled sections until the render thread uploads them.
`ChunkRenderDispatcherInjector` replaces each hard-coded count with a callback that receives the
dispatcher:

- `<init>`: the buffer queue's capacity (`iconst_5` before `newArrayBlockingQueue` and the
  `queueFreeRenderBuilders` store), the worker loop bound (`iconst_2` before `if_icmpge` and
  `new ChunkRenderWorker`) and the buffer loop bound (`iconst_5` before `if_icmpge` and the
  `queueFreeRenderBuilders` read). The injector `require`s exactly one of each, in that order. The
  `bipush 100` task queue is untouched.
- `stopChunkUpdates`: the `list.size() == 5` test that takes back every buffer, so it waits for all
  of this dispatcher's buffers rather than five.

Counts: threads = the chosen count, or Auto = `availableProcessors - 2` clamped to 2-8; buffers =
threads + 3. With the mod off the callbacks return vanilla's 2 and 5. `Minecraft189ChunkBuilding`
reads the setting once per dispatcher (a weak map keyed by the dispatcher) and keeps it, because
the queue is fixed-size and `stopChunkUpdates` must wait for exactly the buffers created.

Vanilla builds its only dispatcher as a field initializer in `RenderGlobal.<init>`, during game
start, and `loadRenderers` (F3+A, joining a world, render distance changes) reuses it. **A thread
change therefore applies after a game restart**, which the settings row says; threads are never
hot-swapped. Each buffer allocates about 10 MiB of direct memory (2,621,440 ints across the four
block layers), so 8 threads use 110 MiB against vanilla's 50 MiB. That counts towards
`-XX:MaxDirectMemorySize`, which defaults to the heap size.

### Async nearby rebuilds (1.8.9)

In `RenderGlobal.setupTerrain`, a dirty section that contains the camera (`isPositionInRenderChunk`,
within 16 blocks per axis of the section origin) is rebuilt synchronously on the render thread with
`renderDispatcher.updateChunkNow` under the profiler section `build near`; every other dirty section
goes into `chunksToUpdate` for the workers. `RenderGlobalInjector.setupTerrain` passes the
`isPositionInRenderChunk` result through `rebuildNearbyNow(Z)Z`, which returns false while the
setting is active, so those sections take the queued path too. This is what 1.21.10's default Chunk
Builder "Threaded" does. The injector `require`s one `isPositionInRenderChunk` call followed by
`ifeq`, `updateChunkNow` on the fall-through path before the branch target, and
`this.chunksToUpdate` at the target; it skips a method that already calls the callback.

Trade-off: block changes in the camera's own section no longer stall the frame, but they can appear
a frame or more later (a broken block can briefly show the section as it was). Off, or with the mod
disabled, the camera's section rebuilds inline as vanilla.

### 1.21.10

Not offered. Vanilla 1.21.10 already compiles sections on a worker pool sized from the CPU and has
Video Settings > Chunk Builder (`prioritizeChunkUpdates`: Threaded, Semi Blocking, Fully Blocking).
