# Optimizations

`OptimizationsMod` holds every performance setting. Its ID, `Optimizations`, is also its settings file.

- A feature runs only while the mod and its own setting are both on, so turning the mod off restores
  vanilla everywhere.
- The mod class holds settings and gates (`entityCullingActive`, …). The engines live beside it in
  core, and native patches live in each version's `injector/` and read those gates.
- Every feature fails open: if something is not as expected, vanilla runs.
- Each feature lists its versions in `OptimizationsMod`, and other versions do not show it.

| Section | Settings | 1.8.9 | 1.21.10 |
| --- | --- | --- | --- |
| Chat | Chat Background, Chat Text Shadow | Both | Text Shadow only. Vanilla has a background option |
| Entity Culling | Entity Culling, Block Entities, Tracing Distance (32-128, default 128), Nametags Through Walls | Yes | Yes |
| Particles | Particle Culling (on) | Yes | Vanilla already culls |
| Chunk Building | Builder Threads (Auto), Async Nearby Rebuilds (on), Fast Visibility Search (on), Region Terrain Renderer (off) | Yes | Vanilla has its own |
| Clouds | Cached Fancy Clouds (on) | Yes | Vanilla already caches its cloud mesh |
| HUD & Text | Text Mesh Cache (off), HUD Caching (off), Refresh Rate (20-120, default 60) | Yes | Vanilla batches both |
| Translucency | Fast Translucent Sorting (on) | Yes | Yes |

What has been checked in-game is in [VALIDATION.md](VALIDATION.md).

## Entity Culling

Skips drawing entities and block entities that solid blocks hide from the camera. Settings are
shown only on versions listed in `OptimizationsMod.ENTITY_CULLING_VERSIONS`.

### Core (`mod/impl/optimizations/culling/`)

- `EntityCulling` holds the rules both versions share: when to open a snapshot, whether labels keep an
  entity visible, and whether to hide an entity or block entity. If a version says culling is not allowed
  for the frame, results are cleared and nothing is hidden.
- `CullingEngine` traces on one daemon thread, at most every 10 ms, using the voxel ray tracer in
  `culling/occlusion/`. That is a Kotlin port of
  [LogisticsCraft/OcclusionCulling](https://github.com/LogisticsCraft/OcclusionCulling) (MIT) at
  commit `b3b6fdd`, and its license ships as `META-INF/licenses/OcclusionCulling-LICENSE.txt`.
  tr7zw/EntityCulling (tr7zw Protective License) and the 1.8.9 port (All Rights Reserved) are
  design references only: no code from them is used.
- The port must answer exactly as the original does, including its float rounding of the first step
  distance and its tie-breaking towards Z. A direct comparison over 20,000 scenes (1.2 million boxes)
  found no differences and equal speed.
- The render thread offers a `CullingSnapshot` (camera, distance, opaque handles and boxes, and a
  `CullingWorld` for block reads) whenever `wantsSnapshot()` is true. The worker publishes an
  identity set of hidden handles; `EntityCulling` reads it with `isCulled`.
- Fail-open rules: boxes over 32 blocks on any axis, non-finite boxes, and boxes outside the
  tracer's range are never culled; failed block reads are transparent; a failed pass clears all
  results. With no snapshot for one second (no world, or culling off), results are cleared.
- The tracer's cache is `(2 * distance)^3 / 4` bytes, which is why the distance is capped at 128.

### 1.8.9

- `RenderGlobal.renderEntities` HEAD: `Minecraft189EntityCulling.beforeEntities` builds a snapshot from
  `loadedEntityList` and, with Block Entities on, every `loadedTileEntityList` entry that has a
  special renderer. The camera is `ActiveRenderInfo.projectViewFromEntity`, so third person traces
  from the real camera.
- Culling stays on in spectator mode, unlike 1.21.10. Each version passes its own condition to
  `EntityCulling.begin`, so the shared rules did not change either one.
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
goes into `chunksToUpdate` for the workers. `RenderGlobalInjector.patchSetupTerrain` passes the
`isPositionInRenderChunk` result through `rebuildNearbyNow(Z)Z`, which returns false while the
setting is active, so those sections take the queued path too. This is what 1.21.10's default Chunk
Builder "Threaded" does. The injector `require`s one `isPositionInRenderChunk` call followed by
`ifeq`, `updateChunkNow` on the fall-through path before the branch target, and
`this.chunksToUpdate` at the target; it skips a method that already calls the callback.

Trade-off: block changes in the camera's own section no longer stall the frame, but they can appear
a frame or more later (a broken block can briefly show the section as it was). Off, or with the mod
disabled, the camera's section rebuilds inline as vanilla.

### Fast visibility search (1.8.9)

Setting `fastVisibilitySearch` (default on). Off, vanilla's search runs unchanged.

**What it replaces.** On nearly every frame in which the camera moves or a chunk updates,
`RenderGlobal.setupTerrain` searches outward from the camera's section to find the visible ones, and
allocates a list node, an entry and an `EnumSet` for each section it reaches. Two vanilla details
matter for matching it: a section is marked as visited before its frustum test, and a path never
turns back on a direction it has used.

**Core.** `optimizations.terrain.SectionVisibilitySearch` runs the same search over integer slots in
reused arrays, so a search allocates nothing, and it returns vanilla's exact `renderInfos` order. The
version supplies a `SectionGraph` with `inFrustum(slot)` and `visibility(slot)` (36 bits,
`from * 6 + to`). Range checks use each column's and row's stored position, so stale grid positions
behave as vanilla.

**Hook.** `RenderGlobalInjector.patchVisibilitySearch` inserts a call before both forward jumps into
the queue loop, after vanilla has seeded the queue. It finds the loop by its single `Queue.isEmpty` and
`Queue.poll`, and requires two forward jumps, one back edge, and no reassignment of its inputs. It adds
no labels, so stack map frames stay valid. `Minecraft189VisibilitySearch` then either drains the queue
and fills `renderInfos`, so vanilla's loop runs zero times, or leaves both untouched.

- Visibility bits are cached per slot by `CompiledChunk` identity. One
  `ContainerLocalRenderInformation` per slot is reused. Its facing, counter and facing set stay at
  their defaults, because only vanilla's loop reads them.
- **Fail-open:** an unexpected type, grid size, slot position, seed or facing order, or any exception
  during the search, leaves the frame to vanilla. Exceptions are reported once.
- **Unchanged:** what triggers a search, the seeding, the frozen-frustum debug path, and everything
  after the search.

### Region terrain renderer (1.8.9)

Setting `terrainRenderer` (default **off**). It stores section meshes in shared buffers and draws each
run of sections with one `glMultiDrawArrays`. See [RENDERER.md](RENDERER.md).

### 1.21.10

Not offered. Vanilla already compiles sections on a worker pool, has its own Chunk Builder option, and
searches for visible sections off the render thread.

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

Offline on Apple silicon with random distances, 1,024 quads take 8 µs against vanilla's 42 µs (1.8.9)
and 18 µs (1.21.10), and 16,384 quads take 0.13 ms against 2.3 ms and 1.3 ms.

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

## Cached Fancy Clouds

Setting `cachedClouds`, "Cached Fancy Clouds" (default **on**), gate `cachedCloudsActive` (mod on,
setting on, version in `CLOUD_CACHE_VERSIONS` = 1.8.9). Shown under a Clouds heading on 1.8.9 only.

### 1.8.9

Vanilla's `RenderGlobal.renderCloudsFancy(partialTicks, pass)` (obf `bfr.c(FI)V`) rebuilds the
whole 8×8-cell cloud mesh through the Tessellator twice a frame (a depth-only pass, then a colour
pass), up to 64 cells × 136 vertices. In a world-load profile it was 23.6% of client-thread
samples, and caching cut that to 0.4%. Reading the method shows the mesh depends on only three things:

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

## HUD & Text

Two 1.8.9-only settings under a "HUD & Text" heading (gate `version in HUD_CACHE_VERSIONS`), both
default **off** until the native check in [VALIDATION.md](VALIDATION.md#hud-and-text-caching-189)
passes. No code was copied from other clients.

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
`HudCachePolicy` (core) decides `LIVE`, `REFRESH` or `REUSE` per `HudLayer` (`VANILLA`,
`ARTEMIS`), shared as `HudCaching.policy`. A layer refreshes when the interval `1 / rate` has
elapsed, the display size or GUI scale changed, `InputGeneration` moved (bumped on every key or
mouse-button press and release through `InputEvent`, not on key repeat, wheel or motion), the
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
