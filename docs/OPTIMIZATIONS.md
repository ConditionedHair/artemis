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
| Chunk Building | Builder Threads (Auto, 1-8; default Auto), Async Nearby Rebuilds (default on), Fast Visibility Search (default on), Region Terrain Renderer (default off) | All four | Not offered (vanilla has a worker pool, Video Settings > Chunk Builder and an off-thread section occlusion graph) |
| Clouds | Cached Fancy Clouds (default on) | Yes | Not offered (vanilla already keeps its cloud mesh in a buffer) |
| HUD & Text | Text Mesh Cache (default off), HUD Caching (default off), Refresh Rate (20-120, default 60) | All three | Not offered (vanilla batches text and GUI geometry) |
| Translucency | Fast Translucent Sorting (default on) | Yes | Yes |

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

### Fast visibility search (1.8.9)

Setting `fastVisibilitySearch` (default on), gate `fastVisibilitySearchActive`. Off, or with the mod
disabled, the callback returns at once and vanilla's search runs unchanged.

**Vanilla.** `RenderGlobal.setupTerrain` sets `displayListEntitiesDirty` whenever the camera's
position, pitch or yaw changed or `chunksToUpdate` is non-empty (block updates and drawn sections
that need a rebuild also set it), which while moving or turning is nearly every frame. Each such frame (unless the terrain frustum is frozen) it
replaces `renderInfos` with a new list, seeds a `LinkedList` queue and searches the
`ViewFrustum.renderChunks` grid (`(2r+1) x 16 x (2r+1)` sections for render distance `r`):

- Seeding, under the profiler section `culling`. With the eye inside the world, the start is the
  eye's section. `getVisibleFacings` flood-fills that section from the eye; if exactly one face is
  open and it is the face behind the view direction, it is dropped. No open face and not a spectator: only the start
  section is drawn (it goes straight to `renderInfos`, the queue stays empty). Otherwise the start
  is queued, and a spectator whose eye is in an opaque block searches with `renderChunksMany` off.
  With the eye below Y 0 or at 256 and above, every frustum-visible section of the bottom (Y 8) or
  top (Y 248) layer is queued, in column order from the grid's absolute X and Z. Seeds are marked
  with `setFrameIndex` and carry no facing, counter 0 and an empty facing set.
- The loop polls each entry into `renderInfos` and tries the six faces in `EnumFacing` order. With
  `renderChunksMany` (normally on) a face is skipped when the entry's facing set holds its opposite
  (paths never turn back) or when the entry was entered through a face and its
  `CompiledChunk.isVisible(entered.opposite, face)` is false. `getRenderChunkOffset` then takes the
  section's stored position plus 16 blocks, rejects it more than `renderDistanceChunks * 16` blocks
  from the camera's chunk origin on X or Z or outside Y 0-255, and returns whatever section occupies
  the slot that position wraps to. A section already marked this frame is skipped; otherwise it is
  marked and then frustum-tested, so a section outside the frustum stays marked. A passing section
  is queued with a new `ContainerLocalRenderInformation` (facing, counter + 1, a copy of the facing
  set plus the face).

That allocates a list node, an entry and an `EnumSet` for every section reached, and frustum-tests
every reached neighbour, on the render thread, every moving frame.

**Core.** `optimizations/terrain/SectionVisibilitySearch` runs the same search over integer slot
indices: one `IntArray` queue that doubles as the result (each section is queued once, after the
seeds), a packed entry face plus six-bit path mask per entry, and an epoch-stamped `IntArray` in
place of the frame index. Buffers grow to the largest grid seen and are reused, so a search
allocates nothing. The adapter supplies a `SectionGraph`: `inFrustum(slot)` and `visibility(slot)`,
36 bits `from * 6 + to`, read only for entered sections when `renderChunksMany` is on. Range checks
use each column's stored X and each row's stored Z, so stale grid positions behave as vanilla.

**1.8.9 adapter.** `RenderGlobalInjector.visibilitySearch` inserts a call before both forward `goto`s
into the queue loop (after layer seeding and after queueing the start section), passing `this`,
`viewFrustum`, `renderDistanceChunks`, `renderInfos`, the queue local, the `renderChunksMany` local,
the `ICamera` parameter and the camera's chunk-origin local. It finds the loop by its single
`Queue.isEmpty` and `Queue.poll`, and `require`s two forward jumps and one back edge to the loop head;
one `Lists.newLinkedList` queue store, `renderInfos` store and `renderChunksMany` local, all before
the first jump; one `getRenderChunkOffset` call inside the loop, whose first argument is the
chunk-origin local; and no reassignment of those inputs between the jumps and the loop's end. It
skips a method that already calls the callback, and adds no labels, so the class's stack map frames
stay valid. `Minecraft189VisibilitySearch` then:

- reads each column's X and each row's Z from the first layer every frame (`2r+1` reads each), and
  whenever they or the grid change checks that every slot holds the section `updateChunkPositions`
  would put there (Y = 16 x layer, each column and row in the slot it wraps to);
- maps each queued seed's `RenderChunk` back to its slot, keeping vanilla's seed entries;
- caches the 36 visibility bits per slot by `CompiledChunk` identity (36 `isVisible` calls per
  rebuilt section) and frustum-tests with the frame's `ICamera` and the section's `boundingBox`;
- keeps one `ContainerLocalRenderInformation` per slot, made by its constructor (found by member
  types, so no obfuscated name is needed) and reused while the slot holds the same `RenderChunk`.
  Their facing, counter and facing set stay at null, 0 and empty: only vanilla's search loop reads
  those (checked across every client class), and it does not run on frames this search handles;
- clears the queue and appends the seeds then the found sections to `renderInfos`.

Fail-open: the mod or setting off, an empty queue, an unexpected argument type, a grid of the wrong
size, a slot whose position does not match, a seed outside the grid, an entry class without the
expected field or constructor, or facings whose order, opposites or offsets differ from core's all
leave the queue and `renderInfos` untouched, and vanilla's loop runs as normal. So does any exception
or linkage error during the search, which is reported once on stderr. The adapter writes neither
until the search has finished.

**Not changed.** The `displayListEntitiesDirty` trigger, the seeding (including `getVisibleFacings`,
which still flood-fills the camera's section each moving frame), the frozen-frustum debug path,
`setFrameIndex` (sections this search reaches keep an older frame index; only `setFrameIndex` reads
it) and everything after the search: `chunksToUpdate`, `build near` and the Async Nearby Rebuilds
callback.

### Region terrain renderer (1.8.9, milestone 2)

Setting `terrainRenderer`, "Region Terrain Renderer" (default **off**), gate `terrainRendererActive`
(mod on, setting on, version in `TERRAIN_RENDERER_VERSIONS` = 1.8.9). `Minecraft189RegionRenderer`
also requires `GLContext.getCapabilities()` to report OpenGL 1.5 and OpenGL 1.4 or
`GL_EXT_multi_draw_arrays`, since core cannot read LWJGL. Design, milestones and the vanilla path
it replaces are in [RENDERER.md](RENDERER.md).

Meshes keep vanilla's 28-byte `DefaultVertexFormats.BLOCK` layout and live in region pages
(`terrain/render/RegionStore` over the `PageBuffers` port; one 1 MiB `GL_ARRAY_BUFFER` per page,
`glBufferData(null)` then `glBufferSubData`). Since milestone 2 the upload copy rewrites each
position from section-local to region-relative (`RegionVertices.copyRegionRelative`). Each layer is
drawn from `DrawListBuilder` runs, in `renderInfos` order (backwards for TRANSLUCENT): per run, bind
the page, set vanilla's four pointers, push one translate to the region's corner minus the camera,
call one `glMultiDrawArrays(GL_QUADS)` (a `glDrawArrays` loop without OpenGL 1.4, or with
`-Dartemis.terrain.multiDraw=false`), then pop. Vanilla's per-section `1.000001` scale is no longer
applied. It works the same with Use VBOs on or off: in region mode vanilla's VBOs and display lists
are never filled or drawn.

Patches (all idempotent, shape-asserted): `RenderGlobalTerrainInjector` (`loadRenderers` HEAD,
`setupTerrain` HEAD plus its `renderContainer.initialize` call, which records the camera,
`renderBlockLayer`'s `addRenderChunk` call and private draw), `ChunkRenderDispatcherInjector.uploadChunk`
(render-thread branch) and `RenderChunkInjector.deleteGlResources` HEAD. Off, every callback returns
at once (the `initialize` callback still calls vanilla's `initialize`) and vanilla's code runs
unchanged; toggling the setting reloads the renderers through the mode latch before the next
`setupTerrain`.

Unchanged: `renderInfos`, entity and particle culling, builder threads, async nearby rebuilds, the
fast visibility search and `QuadSorter`. Verification status is in RENDERER.md, sections 8 and 9.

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

### Fast visibility search (1.8.9)

Setting `fastVisibilitySearch` (default on), gate `fastVisibilitySearchActive`. Off, or with the mod
disabled, the callback returns at once and vanilla's search runs unchanged.

**Vanilla.** `RenderGlobal.setupTerrain` sets `displayListEntitiesDirty` whenever the camera's
position, pitch or yaw changed or `chunksToUpdate` is non-empty (block updates and drawn sections
that need a rebuild also set it), which while moving or turning is nearly every frame. Each such frame (unless the terrain frustum is frozen) it
replaces `renderInfos` with a new list, seeds a `LinkedList` queue and searches the
`ViewFrustum.renderChunks` grid (`(2r+1) x 16 x (2r+1)` sections for render distance `r`):

- Seeding, under the profiler section `culling`. With the eye inside the world, the start is the
  eye's section. `getVisibleFacings` flood-fills that section from the eye; if exactly one face is
  open and it is the face behind the view direction, it is dropped. No open face and not a spectator: only the start
  section is drawn (it goes straight to `renderInfos`, the queue stays empty). Otherwise the start
  is queued, and a spectator whose eye is in an opaque block searches with `renderChunksMany` off.
  With the eye below Y 0 or at 256 and above, every frustum-visible section of the bottom (Y 8) or
  top (Y 248) layer is queued, in column order from the grid's absolute X and Z. Seeds are marked
  with `setFrameIndex` and carry no facing, counter 0 and an empty facing set.
- The loop polls each entry into `renderInfos` and tries the six faces in `EnumFacing` order. With
  `renderChunksMany` (normally on) a face is skipped when the entry's facing set holds its opposite
  (paths never turn back) or when the entry was entered through a face and its
  `CompiledChunk.isVisible(entered.opposite, face)` is false. `getRenderChunkOffset` then takes the
  section's stored position plus 16 blocks, rejects it more than `renderDistanceChunks * 16` blocks
  from the camera's chunk origin on X or Z or outside Y 0-255, and returns whatever section occupies
  the slot that position wraps to. A section already marked this frame is skipped; otherwise it is
  marked and then frustum-tested, so a section outside the frustum stays marked. A passing section
  is queued with a new `ContainerLocalRenderInformation` (facing, counter + 1, a copy of the facing
  set plus the face).

That allocates a list node, an entry and an `EnumSet` for every section reached, and frustum-tests
every reached neighbour, on the render thread, every moving frame.

**Core.** `optimizations/terrain/SectionVisibilitySearch` runs the same search over integer slot
indices: one `IntArray` queue that doubles as the result (each section is queued once, after the
seeds), a packed entry face plus six-bit path mask per entry, and an epoch-stamped `IntArray` in
place of the frame index. Buffers grow to the largest grid seen and are reused, so a search
allocates nothing. The adapter supplies a `SectionGraph`: `inFrustum(slot)` and `visibility(slot)`,
36 bits `from * 6 + to`, read only for entered sections when `renderChunksMany` is on. Range checks
use each column's stored X and each row's stored Z, so stale grid positions behave as vanilla.

**1.8.9 adapter.** `RenderGlobalInjector.visibilitySearch` inserts a call before both forward `goto`s
into the queue loop (after layer seeding and after queueing the start section), passing `this`,
`viewFrustum`, `renderDistanceChunks`, `renderInfos`, the queue local, the `renderChunksMany` local,
the `ICamera` parameter and the camera's chunk-origin local. It finds the loop by its single
`Queue.isEmpty` and `Queue.poll`, and `require`s two forward jumps and one back edge to the loop head;
one `Lists.newLinkedList` queue store, `renderInfos` store and `renderChunksMany` local, all before
the first jump; one `getRenderChunkOffset` call inside the loop, whose first argument is the
chunk-origin local; and no reassignment of those inputs between the jumps and the loop's end. It
skips a method that already calls the callback, and adds no labels, so the class's stack map frames
stay valid. `Minecraft189VisibilitySearch` then:

- reads each column's X and each row's Z from the first layer every frame (`2r+1` reads each), and
  whenever they or the grid change checks that every slot holds the section `updateChunkPositions`
  would put there (Y = 16 x layer, each column and row in the slot it wraps to);
- maps each queued seed's `RenderChunk` back to its slot, keeping vanilla's seed entries;
- caches the 36 visibility bits per slot by `CompiledChunk` identity (36 `isVisible` calls per
  rebuilt section) and frustum-tests with the frame's `ICamera` and the section's `boundingBox`;
- keeps one `ContainerLocalRenderInformation` per slot, made by its constructor (found by member
  types, so no obfuscated name is needed) and reused while the slot holds the same `RenderChunk`.
  Their facing, counter and facing set stay at null, 0 and empty: only vanilla's search loop reads
  those (checked across every client class), and it does not run on frames this search handles;
- clears the queue and appends the seeds then the found sections to `renderInfos`.

Fail-open: the mod or setting off, an empty queue, an unexpected argument type, a grid of the wrong
size, a slot whose position does not match, a seed outside the grid, an entry class without the
expected field or constructor, or facings whose order, opposites or offsets differ from core's all
leave the queue and `renderInfos` untouched, and vanilla's loop runs as normal. So does any exception
or linkage error during the search, which is reported once on stderr. The adapter writes neither
until the search has finished.

**Not changed.** The `displayListEntitiesDirty` trigger, the seeding (including `getVisibleFacings`,
which still flood-fills the camera's section each moving frame), the frozen-frustum debug path,
`setFrameIndex` (sections this search reaches keep an older frame index; only `setFrameIndex` reads
it) and everything after the search: `chunksToUpdate`, `build near` and the Async Nearby Rebuilds
callback.

### Region terrain renderer (1.8.9, milestone 1)

Setting `terrainRenderer`, "Region Terrain Renderer" (default **off**), gate `terrainRendererActive`
(mod on, setting on, version in `TERRAIN_RENDERER_VERSIONS` = 1.8.9). `Minecraft189RegionRenderer`
also requires `GLContext.getCapabilities()` to report OpenGL 1.5 and OpenGL 1.4 or
`GL_EXT_multi_draw_arrays`, since core cannot read LWJGL. Design, milestones and the vanilla path
it replaces are in [RENDERER.md](RENDERER.md).

Milestone 1 keeps vanilla's 28-byte `DefaultVertexFormats.BLOCK` vertices, copied byte for byte
into region pages (`terrain/render/RegionStore` over the `PageBuffers` port; one 1 MiB
`GL_ARRAY_BUFFER` per page, `glBufferData(null)` then `glBufferSubData`), and draws one section at
a time exactly as `VboRenderList` does: `pushMatrix`, `preRenderChunk`, `multModelviewMatrix`,
vanilla's four pointers (set again only when the page changes), one `glDrawArrays(GL_QUADS)` at the
section's first vertex in the page, `popMatrix`, in `renderInfos` order. It works the same with
Use VBOs on or off: in region mode vanilla's VBOs and display lists are never filled or drawn.

Patches (all idempotent, shape-asserted): `RenderGlobalTerrainInjector` (`loadRenderers` HEAD,
`setupTerrain` HEAD, `renderBlockLayer`'s `addRenderChunk` call and private draw),
`ChunkRenderDispatcherInjector.uploadChunk` (render-thread branch) and
`RenderChunkInjector.deleteGlResources` HEAD. Off, every callback returns at once and vanilla's
code runs unchanged; toggling the setting reloads the renderers through the mode latch before the
next `setupTerrain`.

Unchanged: `renderInfos`, entity and particle culling, builder threads, async nearby rebuilds, the
fast visibility search and `QuadSorter`. Verification status is in RENDERER.md, section 8.

### 1.21.10

Not offered. Vanilla 1.21.10 already compiles sections on a worker pool sized from the CPU and has
Video Settings > Chunk Builder (`prioritizeChunkUpdates`: Threaded, Semi Blocking, Fully Blocking).
Its `SectionOcclusionGraph` searches sections off the render thread, so there is no per-frame search
to replace.

## Fast Translucent Sorting

Orders translucent quads back to front faster, with vanilla's exact result. Setting
`fastTranslucentSorting` (default on, under Translucency); gate `fastTranslucentSortingActive`;
versions in `OptimizationsMod.TRANSLUCENT_SORTING_VERSIONS` (1.8.9 and 1.21.10). Written from
vanilla's bytecode, not ported from another mod.

### Contract (`mod/impl/optimizations/sorting/QuadSorter`)

Both versions sort quad indices by one key per quad with the comparator
`(a, b) -> Floats.compare(key[b], key[a])` and a stable sort (1.8.9: `Arrays.sort` on a boxed
`Integer[]`, TimSort; 1.21.10: fastutil `IntArrays.mergeSort` on an `int[]`). So the order is:
larger keys (further quads) first, equal keys in original index order. `Floats.compare` is
`Float.compare`, a total order: `-0.0f` sorts below `0.0f`, and every NaN is equal to every other
NaN and above positive infinity, so NaN keys come first on both versions. No parametrisation is
needed.

`QuadSorter.sortFurthestFirst(keys, count, order)` gives that permutation. Each quad becomes one
`long`: the high half is the complement of the key's `floatToIntBits` pattern with the magnitude
bits of negative patterns flipped (an int that sorts like `Float.compare`, reversed); the low half
is the quad's index. Entries are therefore unique and ascending entry order is exactly vanilla's
order, ties included, so the sort does not need to be stable to give a stable result. Up to 48
quads use an insertion sort, under 256 the JDK's in-place primitive sort, and above that a
four-pass, 8-bit least-significant-digit radix sort on the high half, skipping passes whose digit
is the same for every quad. Buffers (two `long[]`, a 1,024-entry histogram and an `int[]` for the
returning overload) are per thread and grow to the largest count seen on that thread; 1.8.9 sorts on
chunk-builder workers.

Measured offline (JDK 25, Apple silicon; `.cache/quad-sorter/sorter-check.log`), per sort, random
distances: 64 quads 0.6 µs against 1.4 µs (1.8.9, including boxing) and 0.8 µs (1.21.10); 1,024
quads 8 µs against 42 and 18 µs; 16,384 quads 0.13 ms against 2.3 and 1.3 ms; 65,536 quads 0.5 ms
against 11 and 6.5 ms. Under about 50 quads all three take well under a microsecond.

### 1.8.9

`WorldRenderer.sortVertexData(FFF)` has one caller, `RenderChunk.postRenderBlocks` for the
translucent layer, reached from `RenderChunk.rebuildChunk` and `resortTransparency`. Those run on
chunk-builder workers, and on the render thread for vanilla's synchronous nearby rebuilds. It computes each quad's squared distance into a `float[]`,
boxes an `Integer[]` of indices, sorts it with the anonymous comparator `WorldRenderer$1` and then
permutes the quads in `rawIntBuffer` with a `BitSet`. `WorldRendererInjector` replaces only the
single `Arrays.sort(Object[], Comparator)` call with a callback that is also handed the distance
array: it `require`s exactly one such call, immediately preceded by the comparator's `<init>(…[F)V`
whose argument is an `ALOAD` of a local, and skips a method it already patched.
`Minecraft189TranslucentSorting` sorts with `QuadSorter` and rearranges the existing `Integer`
objects in place by following the permutation's cycles, so vanilla's key computation, boxing and
`BitSet` permutation loop are unchanged and the buffer bytes match. Building and sorting 16,384
quads through the real patched method took 0.77 ms against vanilla's 2.9 ms offline.

### 1.21.10

`VertexSorting.byDistance(DistanceFunction)` returns the lambda `lambda$byDistance$2`, which fills a
`float[]` of keys through the distance function and merge-sorts an identity `int[]`. Every
distance sorter goes through it: `byDistance(x, y, z)` (section translucency, from
`SectionRenderDispatcher$RenderSection.createVertexSorting`, used by the compile task and
`ResortTransparencyTask`), `DISTANCE_TO_ORIGIN` (perspective projection) and `ORTHOGRAPHIC_Z`
(`-z` keys, orthographic projection). `MeshData.sortQuads` and `MeshData$SortState.buildSortedIndexBuffer`
are the only callers of `VertexSorting.sort`; immediate-mode buffers reach them from
`MultiBufferSource$BufferSource` with `ProjectionType.vertexSorting()`. `VertexSortingInjector`
replaces the single `IntArrays.mergeSort` call in that lambda with a callback that also receives the
key array; it `require`s the comparator `invokedynamic` (`([F)IntComparator`) and an `ALOAD` before
it. `Minecraft12110TranslucentSorting` writes `QuadSorter`'s order straight into vanilla's `int[]`.
Sorting 16,384 quads took 0.16 ms against vanilla's 1.37 ms offline.

### Fallback

The mod or setting off, a missing `OptimizationsMod`, or a key array shorter than the index array
runs vanilla's own sort with vanilla's comparator. Either path gives the same order, so toggling the
setting never changes what is drawn.

### Verification so far (offline only)

`.cache/quad-sorter/`: `QuadSorter` matched both vanilla sorts on 7,225 seeded key arrays (sizes
0–100,000; many ties, `±0.0`, infinities, NaN payloads, every bit pattern). The real
`InjectionEngine` with each version's full injector list patches the obfuscated `WorldRenderer`
(unsigned 1.8.9 client) and `VertexSorting` (1.21.10 client), re-patching is a no-op with and without
the marker, ASM's verifier accepts both, and `:versions:1.21.10:patchedClient` passes its callback
check. The patched 1.8.9 `sortVertexData` wrote vanilla's exact buffer bytes in 1,800 runs (three
vertex formats, setting on and off), and the patched 1.21.10 sorters returned vanilla's exact order
in 3,600 runs; both loaded under HotSpot's verifier. Not checked in-game.

## Cached Fancy Clouds

Setting `cachedClouds`, "Cached Fancy Clouds" (default **on**), gate `cachedCloudsActive` (mod on,
setting on, version in `CLOUD_CACHE_VERSIONS` = 1.8.9). Shown under a Clouds heading on 1.8.9 only.

### 1.8.9

Vanilla's `RenderGlobal.renderCloudsFancy(partialTicks, pass)` (obf `bfr.c(FI)V`) rebuilds the
whole 8×8-cell cloud mesh through the Tessellator twice a frame (a depth-only pass, then a colour
pass), up to 64 cells × 136 vertices. In the world-load profile below it was 23% of the client
thread. Reading the method shows the mesh depends on only three things:

- the cloud cell, `floor` of the cloud offset (camera X plus drift, camera Z, both in 12-block
  units), which sets the texture offset;
- the cloud colours as the vertex format stores them: each shade (top 1.0, X sides 0.9, Z sides 0.8,
  bottom 0.7) truncated to bytes, from `getCloudColour` (time of day, rain, thunder) and the anaglyph
  pass;
- which horizontal faces exist: with `layerY = cloudHeight - cameraY + 0.33`, bottoms while
  `layerY > -5` and tops while `layerY <= 5`, so a camera above, inside or below the layer gives
  three variants.

Render distance does not enter vanilla 1.8.9's fancy clouds (the grid is fixed), and neither does
Graphics: Fast/Fancy; Video Settings > Clouds alone picks the fast or fancy path. The sub-cell
fraction and the layer's height relative to the camera are only a translation.

`Minecraft189CloudCache` keeps one mesh per anaglyph pass, keyed on the values above plus
`OpenGlHelper.useVbo()`. A mesh is written with vanilla's loops, vertex order, texture coordinates
and colours, but positioned at the cell corner with the layer at Y 0, into a display list (Use VBOs
off: `glNewList` around `Tessellator.draw`) or a `VertexBuffer` (Use VBOs on, drawn with the client
state `WorldVertexBufferUploader` sets for `POSITION_TEX_COLOR_NORMAL`). Each frame it repeats
vanilla's arithmetic in vanilla's types (including the float `cloudTickCounter + partialTicks`),
binds the texture, sets blending, applies vanilla's `scale(12, 1, 12)`, then pushes one
`translate(-fractionU, layerY, -fractionV)` and draws the mesh once per colour-mask pass. It leaves
the GL state vanilla leaves: the scale on the caller's matrix, the last colour mask, colour
`(1, 1, 1, 1)`, blend off and cull on (`resetColor` after each draw, since the colour array leaves the
current colour undefined). Rebuilds happen when the camera or the drift crosses a 12-block cell
(about every 20 s standing still), when the colour bytes change (dawn and dusk, weather), and when the
camera crosses into or out of the layer band.

Patches (`RenderGlobalCloudInjector`, idempotent, shape-asserted): `renderCloudsFancy` HEAD gets
`if (renderCachedClouds(theWorld, locationCloudsPng, partialTicks, pass, cloudTickCounter)) return;`
with an `F_SAME` resume frame (asserts an instance `(FI)V` method that does not start with a frame);
`loadRenderers` and `setWorldAndLoadRenderers` HEAD free every mesh (resource reloads, graphics, VBO
and render distance changes, world change and leaving a world). With the setting or mod off the
callback frees any mesh and returns false, so vanilla's method runs unchanged.

Verified natively (2026-12-18, `.cache/cloud-cache/`): no transformation, linkage or verify errors.
On one paused frame (the Artemis screen pauses singleplayer, so drift and partial ticks are frozen),
F2 screenshots with the setting on, off and on again differ only on cloud silhouettes: 3 of 1.6 M
pixels below the layer, 3 inside it, 10 above it, and 22 above it with Use VBOs on. Those are
rasterisation differences of one float ULP, from translating instead of subtracting the fraction
per vertex; on/on screenshots are identical. Fast graphics and Clouds: Fast drew correctly. Not
checked: anaglyph 3D, the Nether and End (vanilla draws no clouds there), and a dusk transition.

## HUD & Text

Two 1.8.9-only settings under a "HUD & Text" heading (gate `version in HUD_CACHE_VERSIONS`), both
default **off** until the native check in [VALIDATION.md](VALIDATION.md#check-hud-and-text-caching-189)
passes. Design: `docs/superpowers/specs/2026-12-18-hud-and-text-caching-design.md`. The two ideas
were surveyed in another client's 1.8.9 build and reimplemented from scratch; no code was copied.

| Key | Control | Gate |
| --- | --- | --- |
| `textMeshCache` | Text Mesh Cache (default off) | `textMeshCacheActive` (mod on, setting on, `TEXT_MESH_CACHE_VERSIONS` = 1.8.9) |
| `hudCaching` | HUD Caching (default off) | `hudCachingActive` (mod on, setting on, `HUD_CACHE_VERSIONS` = 1.8.9) |
| `hudCacheRate` | Refresh Rate, 20-120 per second (default 60), shown only with HUD Caching on | `hudCacheRatePerSecond` (non-finite falls back to 60, then clamped) |

### Text mesh cache

Vanilla `FontRenderer.renderStringAtPos` draws every glyph with its own `glBegin`/`glEnd`.
`FontRendererInjector` (idempotent, shape-asserted: instance `(Ljava/lang/String;Z)V`, only plain
`RETURN` exits, no leading frame) puts a call to `beginCachedText(this, text, shadow, posX, posY,
red, blue-field, green-field, alpha)` at HEAD. The MCP `blue` and `green` fields hold green and
blue (vanilla's own swap), so they are passed in that order and the cache sees true RGB.

- Result `>= 0` is a hit: the advance is added to `posX` and the method returns. `-1` runs vanilla
  unchanged. `-2` (record) zeroes `posX`/`posY` and runs vanilla inside `GL_COMPILE`. `F_SAME1` and
  `F_SAME` resume frames are inserted because the engine writes with `COMPUTE_MAXS` only.
- Every `RETURN` gets a no-arg `finishCachedText()`. Vanilla's final `RETURN` carries a full frame
  with no locals, so `this` cannot be loaded there: the finish path reads and restores `posX`/`posY`
  through reflected fields instead of bytecode.
- `Minecraft189TextMeshCache` keeps one `TextMeshCacheIndex<Int>` (core) per `FontRenderer`
  instance, because the key (text, shadow, colour, unicode, bidi) does not name the renderer and the
  standard and galactic fonts would collide. Admission on the second sighting within 10 s, idle
  eviction after 10 s checked at most once a second, 4096-entry LRU cap, text containing `§k`/`§K`
  never cached. Cleared on `onResourceManagerReload` RETURN and when the setting turns off.
- Recording only starts when no display list is open (`GL_LIST_INDEX` is 0) and every glyph
  texture the string needs is already loaded: the font sheet for characters in vanilla's ASCII table
  (when not in unicode mode), otherwise `unicode_page_xx` for glyphs with a non-zero width. A texture
  upload issued inside `GL_COMPILE` would be recorded rather than executed.
- GL state: before `glNewList`, `GlStateSync.forgetTexture()` (sets `GlStateManager`'s cached
  binding for the active unit to -1 by reflection) and `forgetColour()` (`resetColor`) make sure the
  first bind and the base `GlStateManager.color` are recorded into the list instead of being skipped
  as redundant. `GL_COMPILE` does not execute, so the new list is replayed at once. After every
  replay both caches are forgotten again, so the next vanilla bind or colour call is issued. The
  list ends with the colour vanilla's loop leaves set.
- A recording left open by an exception is closed and deleted at the next `begin`.

### HUD caching

`LayerCache` (core, `ui/render/cache`) is the seam: `frame(layer)`, `draw(layer, decision, render)`
and `release()`; `GuiRenderer.layerCache` is `null` by default and `Minecraft189LayerCache` on 1.8.9.
`HudCachePolicy` (core, unit-tested) decides `LIVE`, `REFRESH` or `REUSE` per `HudLayer` (`VANILLA`,
`ARTEMIS`), shared as `HudCaching.policy`. A layer refreshes when the interval `1 / rate` has
elapsed, the display size or GUI scale changed, `InputGeneration` moved (bumped on every key or
mouse-button press and release in `Minecraft189Input`, not on key repeat, wheel or motion), the
current screen's identity changed, or the layer was invalidated. The HUD editor forces `LIVE`. A
settings change made through a menu refreshes on close (the screen changes); others show within one
interval.

- **Artemis layer:** `ScreenController.renderHud` draws `HudOverlayScreen` in two passes. The
  `CACHED` pass (every enabled `HudMod` with `drawsLive == false`) goes through `layerCache.draw`;
  the `LIVE` pass (`drawsLive == true`, so far only Mouse Strokes) is drawn on top every frame.
  When caching turns off, `release()` runs once and the policy is invalidated.
- **Vanilla layer:** `GuiIngameInjector` patches `renderGameOverlay`. HEAD (after the existing
  `onOverlayStart`) calls `beginOverlay(this, partialTicks)` and returns early when it answers true;
  every `RETURN` (before the existing `onOverlayEnd`) calls `endOverlay()`. The four live call sites
  (vignette, pumpkin, portal, and the crosshair's `drawTexturedModalRect` after `showCrosshair`) are
  asserted once each and in that order, then redirected to static callbacks that run them only while
  live passes are allowed. On `REFRESH` the cached passes run into the framebuffer with live passes
  suppressed; `endOverlay` closes the capture, draws vignette, pumpkin, portal and crosshair to the
  screen (`LiveOverlayPasses`, same conditions as vanilla) and composites the image on top. On
  `REUSE`, `beginOverlay` calls `setupOverlayRendering`, draws the live passes, composites and
  returns true. Both end with vanilla's closing state (white colour, lighting off, alpha on). The
  existing HEAD hook and the FPS/CPS `RenderGuiEvent` sampling still run every frame.
- **Framebuffer contract:** one `Framebuffer(displayWidth, displayHeight, depth)` per layer,
  recreated on resize, nearest filtering. Capture binds it, clears colour to transparent black and
  depth to 1.0 with raw GL under `glPushAttrib` (scissor off, all masks on), then saves
  `GlStateManager`'s cached blend factors and applies `src, dst, ONE, ONE_MINUS_SRC_ALPHA`.
  `GlStateManagerInjector` forces the alpha factors of `tryBlendFuncSeparate` to `ONE,
  ONE_MINUS_SRC_ALPHA` while capturing and turns `blendFunc(s, d)` into `tryBlendFuncSeparate(s, d,
  ONE, ONE_MINUS_SRC_ALPHA)`, so the image holds premultiplied alpha and translucent backgrounds do
  not punch holes. Capture ends by restoring the saved blend factors and rebinding Minecraft's
  framebuffer (which resets the viewport). The composite is one textured quad over the scaled
  screen (V flipped) with `ONE, ONE_MINUS_SRC_ALPHA`, alpha test, depth test, lighting and fog off,
  inside `glPushAttrib(ENABLE | COLOR_BUFFER | DEPTH_BUFFER | TEXTURE | CURRENT)` with raw GL, so the
  previous state comes back exactly and `GlStateManager`'s cache stays valid.
- **Fallback:** with `OpenGlHelper.isFramebufferEnabled()` false or framebuffer creation failing,
  every decision draws live and one warning is logged. A `REUSE` without an image draws live.

Static checks (2026-12-18): a scratch harness applied the injection engine to the obfuscated
`avn` (FontRenderer), `bfl` (GlStateManager) and `avo` (GuiIngame), confirmed a second pass is a
no-op, ran ASM's `CheckClassAdapter` and loaded each class with the version bumped to 51 so the
JVM checks every StackMapTable frame strictly. All passed. Native results are in VALIDATION.md.

## World-load profile: 1.8.9 vs 1.21.10 (2026-12-18)

Not a feature: a measurement to guide the next one. Both `runClient` clients loaded their existing
superflat "New World" with JFR (`settings=profile`, started with `jcmd` at the main menu) on an
M1 Pro. 1.8.9: render distance 8, Use VBOs off, fancy graphics and clouds on, maxFps 260, vsync off,
x86_64 Temurin 8 under Rosetta, `-Xmx2G`, Parallel GC. 1.21.10: render distance 12, maxFps 120, vsync
on, arm64 Temurin 25, default heap, G1. Recordings and logs are in `.cache/load-profile/`.

- **Server start to join**: about 2 s (1.8.9) and 1 s (1.21.10, which loads 49 chunks for the
  player's spawn). Neither is the felt lag in an existing flat world.
- **GC**: no pause over 23 ms in either. 1.8.9's `System.gc()` calls are already removed (MemoryFix).
- **1.8.9 client thread after join** (585 samples): 37% `SDL_GL_SwapWindow`, **23%
  `RenderGlobal.renderCloudsFancy`** (cloud geometry rebuilt in immediate mode every frame), 9% other
  GL, 5% region terrain draw, 3% entities. It never idles. The chunk builder threads were nearly idle,
  so terrain compiles are not the cost in a flat world.
- **1.21.10 render thread after join** (663 samples): 42% idle in the FPS limiter's
  `glfwWaitEventsTimeout`, 18% swap. It has headroom; its chunk work runs on `Worker-Main` threads.
- **Clock caveat**: JFR's timestamps under Rosetta run about 2.5 times slow (94 s of recording carried
  37 s of timestamps). Line samples up with the game log by ratio, not by wall time.

Candidates, largest first: ~~cache fancy cloud geometry in a display list or VBO and rebuild it only
when the cloud offset crosses a cell~~ (done: [Cached Fancy Clouds](#cached-fancy-clouds)); remove
the Rosetta layer (arm64 Java 8 with arm64 natives); then frame-time logging to catch spikes, which a
CPU profile cannot show. Not yet profiled: a world that needs generation, a normal (non-flat) world, and
Use VBOs on.

**Re-profile with Cached Fancy Clouds** (same machine, world and 1.8.9 settings; JFR started at the
main menu after quitting the world, then the world reloaded; `.cache/cloud-cache/189-cached.jfr` and
`profile-compare.txt`). Counting Client thread execution and native samples from the first
`RenderGlobal` frame: `renderCloudsFancy`, including the cached callback, fell from 135 of 571
samples (23.6%) to 2 of 546 (0.4%, one of them a mesh rebuild). `SDL_GL_SwapWindow` rose from 37.7%
to 41.9%: the thread still never idles at maxFps 260, it now spends the time on more frames. Frame
rate itself was not measured.
