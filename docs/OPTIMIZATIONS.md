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
| Chunk Building | Builder Threads (Auto, 1-8; default Auto), Async Nearby Rebuilds (default on), Fast Visibility Search (default on) | All three | Not offered (vanilla has a worker pool, Video Settings > Chunk Builder and an off-thread section occlusion graph) |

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

### 1.21.10

Not offered. Vanilla 1.21.10 already compiles sections on a worker pool sized from the CPU and has
Video Settings > Chunk Builder (`prioritizeChunkUpdates`: Threaded, Semi Blocking, Fully Blocking).
Its `SectionOcclusionGraph` searches sections off the render thread, so there is no per-frame search
to replace.
