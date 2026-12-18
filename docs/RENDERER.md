# Region terrain renderer (1.8.9): design and plan

Status: **milestones 1 and 2 implemented**. Milestone 1 is verified offline and partly in game
(section 8). Milestone 2 is verified offline only (section 9). Milestones 3 to 6 are not started. This document records how vanilla 1.8.9 draws
terrain, which Artemis patches already sit on that path, what OpenGL the game gets under Pylon,
and the design and milestones for replacing the per-section terrain draw with region buffers and
multi-draw. Each milestone ships behind one `OptimizationsMod` setting that falls back to vanilla.

This is a 1.8.9 project because the 1.8.9 integration (`GL_QUADS`, the fixed-function matrix
stack, `VboRenderList`'s pointers, LWJGL 2 capabilities) has no counterpart in 1.21.10's
Blaze3D pipeline, not because 1.21.10 already draws terrain by region. Shared algorithms (mesh
encoding, region allocation, draw-list building, face-culling decisions) live in `core` so they
are testable without Minecraft or LWJGL, and a 1.21.10 integration could reuse them.

Vanilla 1.21.10 still draws terrain one section at a time. Read from
`versions/1.21.10/build/minecraft/client-named.jar` with `javap -c -p` (dumps under
`.cache/terrain-1.21.10/`): every `SectionBuffers` owns its own vertex `GpuBuffer`, and
`ChunkSectionsToRender.renderGroup` hands each layer's per-section `RenderPass.Draw` list to
`drawMultipleIndexed`. Despite the name, `GlCommandEncoder.executeDrawMultiple` is a Java loop:
per draw it sets the index and vertex buffer, runs the draw's uniform uploader (the section's
dynamic-transform slice), then `drawFromBuffers` binds the vertex array and issues one
`glDrawElementsInstancedBaseVertex` (or `glDrawElementsInstanced`). There is no
`glMultiDrawElements*`, no shared region buffer, no compact vertex format and no per-facing
culling. What 1.21.10 does already have is section compilation on a worker pool and an
off-thread section occlusion graph, which is why the other Chunk Building settings are not
offered there.

Measured once natively on 2026-12-18 (Apple M1 Pro, macOS OpenGL 4.1 over Metal, 1708 x 960,
render distance 12, Fancy, VSync off, no frame cap, Artemis Optimizations disabled, creative
world at noon, camera still, 187 sections drawn). Evidence: `.cache/terrain-1.21.10/` (F3+L
profile zip, `terrain.jfr`, restored `backup/`).

- F3+L, 10 s: 3,028 frames, mean 3.29 ms (about 300 FPS), median 2.86, p95 5.16, p99 6.40 ms.
  `level > executeFrameGraph > main > terrain` is 18.2% of render-thread time, about 0.6 ms a
  frame. `blit` (43.8%) and `updateDisplay` (18.7%) dominate, and mean GPU use is 51%.
- JFR on the render thread (obfuscated frames mapped with `client.txt`): of the samples inside
  `ChunkSectionsToRender.renderGroup`, 86% sit in the driver under `glDrawElements` called from
  `executeDrawMultiple`, and the rest in buffer, VAO and uniform binding and Java iteration. The
  per-section draw call itself is the cost, which is what region buffers and multi-draw remove.

So on this scene a region renderer could save at most the 0.6 ms terrain slice, about 15 to 20% of
frame time, and less if Apple's driver loops `glMultiDrawElements` internally. The share should
grow with more visible sections (higher render distance, open terrain). One scene on one
machine: repeat at render distance 32 and on Windows or Linux drivers before deciding on a
1.21.10 port.

Sodium (CaffeineMC/sodium, PolyForm Shield) and Carbon-Mod (ChlorineMC/Carbon-Mod, LGPL-3.0) are
design references only. No code is copied or translated from either.

## 1. Vanilla 1.8.9 terrain path

Read from `.cache/minecraft/client-1.8.9-mcp.jar` with `javap -c -p` (dumps under
`.cache/chunk-renderer/javap/`). Graphify does not index vanilla classes, so this section is the
record of the vanilla side.

### Frame order (`EntityRenderer.renderWorldPass(int pass, float partialTicks, long finishTime)`)

1. `setupCameraTransform`, frustum, `setupFog(-1)`, sky, clouds, `setupFog(0)`.
2. Bind `TextureMap.locationBlocksTexture`, `RenderHelper.disableStandardItemLighting`.
3. `RenderGlobal.setupTerrain(...)`: section visibility search, fills `renderInfos`
   (Artemis: fast visibility search, async nearby rebuilds).
4. `RenderGlobal.updateChunks(finishTime)`: runs queued uploads on the render thread.
5. Opaque terrain, all inside one `pushMatrix`:
   - `disableAlpha`, `renderBlockLayer(SOLID, ...)`
   - `enableAlpha`, `renderBlockLayer(CUTOUT_MIPPED, ...)`
   - block atlas `setBlurMipmap(false, false)`, `renderBlockLayer(CUTOUT, ...)`, `restoreLastBlurMipmap`
   - `shadeModel(GL_FLAT)`, `alphaFunc(GL_GREATER, 0.1)`.
6. `renderEntities` (Artemis: culling snapshot at HEAD; iterates `renderInfos` for block entities),
   selection box, block damage, lit particles, particles (Artemis: particle culling), weather,
   world border.
7. `setupFog(0)`, `enableBlend`, `depthMask(false)`, bind blocks atlas, `shadeModel(GL_SMOOTH)`,
   `renderBlockLayer(TRANSLUCENT, ...)`, then `shadeModel(GL_FLAT)`, `depthMask(true)`.
8. Hand, overlay (`GuiIngame.renderGameOverlay`, Artemis frame phases), Artemis GUI
   (`RenderGuiEvent` at `updateCameraAndRender` RETURN).

`GL_CULL_FACE` is on for terrain (`enableCull` at the top of `renderWorldPass`).

### `RenderGlobal.renderBlockLayer(EnumWorldBlockLayer, double, int, Entity): int`

- TRANSLUCENT only: if the viewer moved more than 1 block since the last resort, schedules
  `ChunkRenderDispatcher.updateTransparencyLater` for the first 15 sections in `renderInfos` whose
  translucent layer has started.
- Walks `renderInfos` forwards (or **backwards** for TRANSLUCENT), skips sections whose
  `CompiledChunk.isLayerEmpty(layer)`, and calls `renderContainer.addRenderChunk(renderChunk, layer)`.
  Returns the count.
- Calls the private `renderBlockLayer(EnumWorldBlockLayer)`.

### Private `renderBlockLayer(EnumWorldBlockLayer)`

`entityRenderer.enableLightmap()`; when `OpenGlHelper.useVbo()`, enables the vertex, colour,
texcoord (unit 0) and texcoord (lightmap unit) client arrays; `renderContainer.renderChunkLayer(layer)`;
disables them again from `DefaultVertexFormats.BLOCK`'s elements (with `resetColor`);
`entityRenderer.disableLightmap()`.

`enableLightmap` selects the lightmap unit, sets its **texture matrix** to
`scale(1/256) translate(8, 8, 8)`, binds the lightmap with `GL_LINEAR` and `GL_CLAMP`, enables
`TEXTURE_2D` there and returns to unit 0.

### Containers (`ChunkRenderContainer`, built in `loadRenderers`)

`renderContainer` is a `VboRenderList` when `OpenGlHelper.useVbo()` (driver VBO support **and**
`GameSettings.useVbo`), otherwise a `RenderList`. **`GameSettings.useVbo` defaults to false**, so
vanilla's default path is display lists. Both share `initialize(viewX, viewY, viewZ)` (clears the
list), `addRenderChunk`, and `preRenderChunk` (`translate(section - view)` in float).

- `VboRenderList.renderChunkLayer`: per section `pushMatrix`, `preRenderChunk`,
  `RenderChunk.multModelviewMatrix`, `VertexBuffer.bindBuffer`, four pointer calls
  (`glVertexPointer(3, FLOAT, 28, 0)`, `glColorPointer(4, UNSIGNED_BYTE, 28, 12)`,
  `glTexCoordPointer(2, FLOAT, 28, 16)`, lightmap unit `glTexCoordPointer(2, SHORT, 28, 24)`),
  `glDrawArrays(GL_QUADS, 0, count)`, `popMatrix`. Then unbinds `GL_ARRAY_BUFFER`, `resetColor`,
  clears the list.
- `RenderList.renderChunkLayer`: per section `pushMatrix`, `preRenderChunk`,
  `glCallList(ListedRenderChunk.getDisplayList(layer, compiled))`, `popMatrix`.

So vanilla costs roughly 10 GL calls per visible section per non-empty layer (VBO path).

`RenderChunk.multModelviewMatrix` multiplies a per-section matrix built once in
`initModelviewMatrix`: `translate(-8,-8,-8) scale(1.000001) translate(8,8,8)` (a seam-hiding
scale about the section centre).

### Vertex format `DefaultVertexFormats.BLOCK` (stride 28)

| Offset | Element | Type |
| --- | --- | --- |
| 0 | position, section-local (the builder's `setTranslation(-x, -y, -z)`) | 3 x float |
| 12 | colour RGBA | 4 x ubyte |
| 16 | block atlas UV | 2 x float |
| 24 | lightmap (block, sky), 0..240 | 2 x short |

Primitives are `GL_QUADS` (mode 7), counter-clockwise.

### Compile and upload

- Workers (`ChunkRenderWorker`, count set by Artemis builder threads) run
  `RenderChunk.rebuildChunk` or `resortTransparency`. `preRenderBlocks` begins a `WorldRenderer` per
  layer with `BLOCK`; `postRenderBlocks` sorts TRANSLUCENT with `sortVertexData` (Artemis:
  `QuadSorter`), stores the `WorldRenderer$State` and calls `finishDrawing`.
- The worker then calls `ChunkRenderDispatcher.uploadChunk(layer, worldRenderer, renderChunk,
  compiledChunk)` for each started layer. Off the render thread this queues a
  `ChunkRenderDispatcher$3` task in `queueChunkUploads`; `runChunkUploads` (from
  `RenderGlobal.updateChunks`) runs it on the render thread, which calls `uploadChunk` again.
- On the render thread `uploadChunk` calls either `uploadVertexBuffer` (VBO: `glBufferData`
  `GL_STATIC_DRAW` into the section's per-layer `VertexBuffer`) or `uploadDisplayList`
  (`glNewList`, push, `multModelviewMatrix`, `WorldVertexBufferUploader.draw`, pop, `glEndList`),
  then `worldRenderer.setTranslation(0, 0, 0)` and an immediate future.
- When every layer future completes, the worker's callback calls `RenderChunk.setCompiledChunk`
  (render thread, because the futures complete there) and frees the `RegionRenderCacheBuilder`.

### Lifecycle

- `RenderGlobal.loadRenderers` (world load, render distance, F3+A, resource reload, VBO toggle)
  rebuilds `renderContainer` and the `ViewFrustum`; `ViewFrustum.deleteGlResources` calls
  `RenderChunk.deleteGlResources` on every section.
- `ViewFrustum.updateChunkPositions` **reuses `RenderChunk` objects** for new positions:
  `RenderChunk.setPosition` calls `stopCompileTask`, which sets `compiledChunk = CompiledChunk.DUMMY`
  (every layer empty) until the section is rebuilt. A queued upload for the old position can still
  arrive afterwards.

### Fog and state the renderer must reproduce

`setupFog` uses `GL_LINEAR` (start/end from render distance, or near values in lava, blindness and
`doesXZShowFog`) or `GL_EXP` (water density 0.1 or less with Respiration/Water Breathing, lava 2.0).
When `GL_NV_fog_distance` is present it sets `GL_FOG_DISTANCE_MODE_NV = GL_EYE_RADIAL_NV`, so fog
is **radial** on those drivers (including this Mac, see section 3) and eye-plane depth elsewhere.
It also enables `COLOR_MATERIAL` and fog. Terrain colour is vertex colour x atlas (unit 0, modulate)
x lightmap (unit 1, modulate), then alpha test (`GL_GREATER 0.1` for cutout layers; disabled for
SOLID), then fog.

## 2. Artemis code on or near this path

From `graphify-out/` (`query`, `explain`, `path`) and the injector list in
`platform/minecraft189/injector/Injectors.kt`. None of these patch the seams proposed in section 5,
and the graph shows no structural edge between them beyond the shared `Injector` base.

| Feature | Native seam | Adapter | Core | Contract the new renderer must keep |
| --- | --- | --- | --- | --- |
| Entity and block-entity culling | `RenderGlobalInjector.renderEntities` (HEAD); gates in `RenderManagerInjector.shouldRender`, `TileEntityRendererDispatcherInjector.renderTileEntity` | `Minecraft189EntityCulling` | `culling/CullingEngine`, `OcclusionCullingInstance` | `renderEntities` still runs and still reads `renderInfos` and each `CompiledChunk`'s tile entities |
| Particle culling | `EffectRendererInjector` (`renderParticles`, `renderLitParticles`) | `Minecraft189ParticleCulling` | none | Runs between opaque and translucent terrain; GL state after opaque terrain must be vanilla's |
| Builder threads | `ChunkRenderDispatcherInjector` (`<init>`, `stopChunkUpdates`) | `Minecraft189ChunkBuilding` | none | Meshes still arrive through `uploadChunk`, from any worker |
| Async nearby rebuilds | `RenderGlobalInjector.setupTerrain` | `Minecraft189ChunkBuilding` | none | Same |
| Fast visibility search | `RenderGlobalInjector.visibilitySearch` (setupTerrain) | `Minecraft189VisibilitySearch` | `terrain/SectionVisibilitySearch` | `renderInfos` stays the single, ordered source of visible sections |
| Fast translucent sorting | `WorldRendererInjector.sortVertexData` | `Minecraft189TranslucentSorting` | `sorting/QuadSorter` | Translucent quads arrive already sorted; the encoder must keep quad order |
| Frame phases | `GuiIngameInjector`, `EntityRendererInjector.callRenderGuiEvent` | none | `perf/FramePhases` | Measurement only; useful for before/after numbers |
| GUI and nametags after the world | `Minecraft189Renderer`, `Minecraft189RenderState`, `Minecraft189Nametags`, `Minecraft189MenuFont` | | | They trust `GlStateManager`'s caches and assume program 0, VAO 0, no bound `GL_ARRAY_BUFFER` |

## 3. OpenGL baseline

Pylon 0.3.3 (`pl.tomgirl.pylon.window.GlSurface.configureContext`, read from its sources jar) sets
only double buffering, alpha, depth, stencil and stereo. It sets **no** context version, profile or
flags, so SDL 3's defaults decide.

**macOS (verified).** A standalone probe that creates a hidden SDL 3 window with Pylon's exact
attributes through Pylon's bundled LWJGL 3 (`.cache/chunk-renderer/gl-probe-macos.log`) reported:

- `GL_VERSION 2.1 Metal - 91.7`, renderer Apple M1 Pro, GLSL 1.20 (legacy compatibility profile).
- Present: `glMultiDrawArrays`, `GL_APPLE_vertex_array_object`, `GL_ARB_draw_elements_base_vertex`,
  `GL_APPLE_flush_buffer_range`, `GL_NV_fog_distance`, `GL_EXT_gpu_shader4`,
  `GL_ARB_half_float_vertex`, `GL_ARB_shader_texture_lod`.
- Absent: OpenGL 3.0+, `GL_ARB_vertex_array_object`, `GL_ARB_multi_draw_indirect`,
  `GL_ARB_draw_indirect`, `GL_ARB_copy_buffer`, `GL_ARB_map_buffer_range`, `GL_ARB_buffer_storage`,
  `GL_ARB_vertex_type_2_10_10_10_rev`.

The probe did not launch Minecraft, so there was no game state to restore.

**Windows and Linux (assumed, not probed).** With no version or profile requested, SDL creates a
legacy context through WGL or GLX, which drivers answer with their highest compatibility profile:
typically 4.6 on current NVIDIA, AMD and Intel drivers on Windows, and 4.5 to 4.6 compatibility on
Mesa's radeonsi, iris and llvmpipe. Older Mesa drivers may stop at 3.0 or 3.1. Re-run the probe
(`GlProbe.java`, kept with the log) on each before relying on anything above 2.1.

| Feature | Core version | macOS under Pylon | Typical Windows/Linux | Use in this design |
| --- | --- | --- | --- | --- |
| `glMultiDrawArrays` | 1.4 | Yes | Yes | Required from milestone 2; fallback is a `glDrawArrays` loop |
| VBOs, `glBufferSubData` | 1.5 | Yes | Yes | Required |
| GLSL 1.10 / 1.20 with compatibility built-ins | 2.0 / 2.1 | 1.20 | Yes | Milestone 3 shader is `#version 120`; without GL 2.0 stay on milestone 2 |
| VAOs | 3.0 or ARB/APPLE ext | APPLE ext | Yes | One per page when present; otherwise set pointers per page and disable vanilla's client arrays around the draw |
| Base-vertex draws | 3.2 or ARB ext | Yes (ext) | Yes | Not needed for `GL_QUADS` arrays; enables an indexed-triangle variant if Apple's quad emulation proves slow |
| `glMultiDrawArraysIndirect` | 4.3 | No | Yes | Not used: the client-array multi-draw is already one call per page |
| `glCopyBufferSubData` | 3.1 | No | Yes | Not used: arenas grow by adding pages, never by copying |

`GL_QUADS` is valid in every compatibility context above. Whether Apple's Metal-backed driver
converts quads cheaply is unknown and is measured in milestone 2.

## 4. Goals and non-goals

Goals: fewer GL calls and state changes per frame for terrain; a compact vertex format; skip
whole face groups that point away from the camera; vanilla pixels (or measured, bounded
differences); every existing optimisation keeps working; one setting restores vanilla.

Non-goals for this project: replacing the visibility search (already done), occlusion culling
beyond vanilla's, GPU-driven culling, indirect draws, changing block models or lighting, OptiFine
or shader-pack compatibility.

## 5. Design

### Seams in vanilla (version module)

Four small patches, all in `versions/1.8.9`, each idempotent with instruction-shape assertions:

1. **`RenderGlobal.renderBlockLayer(EnumWorldBlockLayer, double, int, Entity)`**:
   - replace the `ChunkRenderContainer.addRenderChunk(renderChunk, layer)` call with a static
     callback that adds the section to the region draw list while the region renderer is active,
     and otherwise calls `addRenderChunk`. Vanilla's walk order (forwards, or backwards for
     TRANSLUCENT), its empty-layer filter, translucent resort scheduling, profiler sections and
     return value stay as they are;
   - guard the private `renderBlockLayer(layer)` call with a callback that draws the region list
     (with `enableLightmap`/`disableLightmap` around it) and skips the vanilla call when it drew.
2. **`ChunkRenderDispatcher.uploadChunk`**, render-thread branch: before `uploadVertexBuffer` /
   `uploadDisplayList`, offer `(layer, worldRenderer, renderChunk, compiledChunk)` to the region
   store; when it takes the mesh, jump to vanilla's `setTranslation(0, 0, 0)` and immediate future.
   This covers both VBO and display-list modes and both rebuilds and translucent resorts.
3. **`RenderChunk.deleteGlResources`** HEAD: free the section's allocations.
4. **`RenderGlobal.loadRenderers`** HEAD: latch the renderer mode for the new `ViewFrustum` and
   clear every region.

Stale meshes need no further hook. Each allocation records the `CompiledChunk` it was built for;
the draw list uses it only while `renderChunk.compiledChunk` is that object. A repositioned section
(`stopCompileTask` sets `DUMMY`) or a late upload therefore never draws, and its space is reclaimed
on its next upload or `deleteGlResources`.

**Mode latch.** The active mode is captured at `loadRenderers`, never read live mid-frame. Each
frame the adapter compares `OptimizationsMod.terrainRendererActive` with the latched mode and, when
they differ, calls `renderGlobal.loadRenderers()` on the game thread before `setupTerrain`. Vanilla
VBOs or display lists are then rebuilt for vanilla mode, and region pages for region mode, so the
setting (or the mod toggle) can change at any time without a half-built frame. While region mode is
latched, vanilla per-section buffers stay empty, so no memory is duplicated.

### Core modules (`core/.../mod/impl/optimizations/terrain/render/`)

Plain Kotlin over `ByteBuffer`, `IntArray` and `Any` section handles, as `SectionVisibilitySearch`
does. Three modules:

- **`SectionMeshEncoder`**: `encode(blockVertices: ByteBuffer, vertexCount: Int, sectionIndex: Int,
  keepOrder: Boolean, out: EncodedMesh)`. Input is vanilla `BLOCK` bytes; output is compact vertices
  grouped into face buckets with per-bucket vertex ranges and plane bounds (section 5, "Face
  culling"). `keepOrder` (TRANSLUCENT) keeps quad order and uses one bucket. Pure and
  allocation-free with reused output. Tested by round-tripping positions, colours, UVs and
  lightmap values within stated precision, and by checking bucket assignment on synthetic quads.
- **`RegionStore`**: owns regions, pages and allocations. Interface:
  `place(section: Any, x: Int, y: Int, z: Int, layer: Int, token: Any, mesh: EncodedMesh)`,
  `remove(section: Any)`, `clear()`, plus `stats`. It writes through a `PageBuffers` port
  (`create(bytes): Int`, `write(page, offset, ByteBuffer)`, `delete(page)`). Two adapters make that
  a real seam: the GL one in `versions/1.8.9` and an in-memory fake in tests.
- **`DrawListBuilder`**: `begin(layer, cameraX, cameraY, cameraZ)`, `add(section: Any, token: Any)`
  in vanilla's order, `finish(out: DrawRuns)`. A run is one page with its region origin relative to
  the camera (computed in double, stored as float like vanilla's `preRenderChunk`) and `firsts` /
  `counts` arrays. Consecutive sections on the same page join one run; a page change starts a new
  run, so the order of every draw is exactly the order of `add` calls. Face-bucket culling happens
  here. Tested against the fake store for order preservation (including TRANSLUCENT across region
  boundaries), culling conservativeness and run merging.

The GL code, shader and LWJGL calls stay in `versions/1.8.9` (`Minecraft189RegionRenderer`). There
is one GL adapter, so no rendering interface goes into `core`.

### Regions, pages and allocation

- A region is 8 x 4 x 8 sections (128 x 64 x 128 blocks) on a fixed world grid
  (`sectionX >> 3, sectionY >> 2, sectionZ >> 3`), so 1.8.9's 16 section rows make 4 region rows and
  a section's index in its region fits in 8 bits.
- A region owns a list of **pages**, each one VBO (default 1 MiB, larger for a single oversized
  mesh). Every section layer is one contiguous allocation in one page, found first-fit in the page's
  free list with coalescing. When no page fits, the region adds a page; empty pages are deleted.
  Pages never grow or move, because macOS has no `glCopyBufferSubData` and reading back would stall.
- Uploads use `glBufferSubData` into the allocation. Page creation uses `glBufferData` with null
  data. Fragmentation is bounded by section churn; a later milestone may compact a sparse page by
  re-requesting its sections from the builder rather than copying bytes.

### Compact vertex format (20 bytes, milestone 3)

| Offset | Attribute | Encoding |
| --- | --- | --- |
| 0 | position | 3 x u16, section-local `[-8, 24)` blocks at 1/2048-block steps |
| 6 | section index in region | u8 (as float) |
| 7 | face bucket | u8 (debug only) |
| 8 | colour | 4 x u8 normalised |
| 12 | atlas UV | 2 x u16 normalised (1/65536 of the atlas) |
| 16 | lightmap (block, sky) | 2 x u8, unnormalised 0..240 |
| 18 | padding | 2 bytes |

That is 28 to 20 bytes (-29%). The encoder rejects (falls back to vanilla for that section, with a
counted warning) any mesh whose positions leave `[-8, 24)` or whose lightmap exceeds 255.

### Shader (milestone 3, `#version 120`, compatibility built-ins)

- Vertex: section offset from the index (`x = mod(i, 8)`, `z = mod(floor(i / 8), 8)`,
  `y = floor(i / 64)`, times 16), plus the run's region origin uniform, plus the decoded position;
  apply the seam-hiding `1.000001` scale about the section centre as vanilla's matrix does; then
  `gl_ModelViewProjectionMatrix`, so view bobbing and nausea warp still apply. Lightmap coordinate
  through `gl_TextureMatrix[1]`, as vanilla's texture matrix does. Fog coordinate is `length(eye)`
  when the driver reports `GL_FOG_DISTANCE_MODE_NV == GL_EYE_RADIAL_NV`, otherwise `abs(eye.z)`,
  read once per frame.
- Fragment: `texture2D(atlas, uv) * colour * texture2D(lightmap, lm)`; explicit alpha test from
  `GlStateManager`'s cached alpha state (`discard` when `a <= ref` and the test is enabled); fog from
  `gl_Fog` with a mode uniform (`GL_LINEAR` or `GL_EXP`) and the fog-enabled flag.
- Mipmaps and blur need nothing: the sampler uses the bound atlas's filters, which vanilla changes
  between CUTOUT_MIPPED and CUTOUT.
- Attributes bound with `glBindAttribLocation`, position at location 0.
- On exit the renderer restores program 0, VAO 0, `GL_ARRAY_BUFFER` 0, the attribute arrays it
  enabled, `resetColor`, and the active and client-active texture units. It changes nothing that
  `GlStateManager` caches.

### Face culling (milestone 4)

At encode time, each quad of a SOLID, CUTOUT_MIPPED or CUTOUT mesh goes into the bucket of its
geometric normal when that normal is exactly axis-aligned (`+X, -X, +Y, -Y, +Z, -Z`), otherwise into
UNASSIGNED. Each axis bucket records the minimum and maximum plane coordinate of its quads. The draw
list skips bucket `+X` when `cameraX < minPlaneX` (and the matching tests for the other five), which
is exactly the condition under which `GL_CULL_FACE` would discard every quad in it. Buckets are laid
out contiguously so visible ones usually merge into one `(first, count)` range. The result is
pixel-identical by construction; it only saves vertex work. TRANSLUCENT is never bucketed.

### Translucency

- `sortVertexData` (with `QuadSorter`) still sorts each section's quads on the worker, and the
  encoder keeps their order.
- The draw list takes TRANSLUCENT sections in vanilla's backwards `renderInfos` order. Runs break
  on page changes, and draws inside one `glMultiDrawArrays` execute in array order, so the
  back-to-front order across sections and regions is exactly vanilla's.
- Resorts arrive through `uploadChunk(TRANSLUCENT, ...)` with the section's current
  `CompiledChunk`, so they replace that allocation in place when the size is unchanged.

### Mesh flow from the builder

- Milestones 1 to 4: the render-thread `uploadChunk` branch encodes and writes the mesh. This is
  the same thread and timing as vanilla's `glBufferData`, so `runChunkUploads`' time budget still
  applies.
- Milestone 5: encode on the worker inside `uploadChunk`'s off-thread branch (into a pooled direct
  buffer attached to the queued task), so the render thread only does `glBufferSubData`. This keeps
  builder threads and async nearby rebuilds doing the expensive part off-thread.

### Setting

`OptimizationsMod.terrainRenderer` ("Region Terrain Renderer", Chunk Building section, **default
off** until milestone 6), `TERRAIN_RENDERER_VERSIONS = [1.8.9]`, gate `terrainRendererActive`
(mod enabled, setting on, version supported, and the context has GL 1.5 and `glMultiDrawArrays`;
the shader path also needs GL 2.0). Turning it off, or disabling the mod, reloads into vanilla's
renderer through the mode latch.

### Verifying visual parity

- Fixed test world and camera poses: plains at noon, forest (fancy and fast leaves), underwater
  (EXP fog), lava, Nether (`doesXZShowFog`), Blindness, rain, stained glass and water seen through
  each other across a region boundary, render distance 2 and 16, mipmap levels 0 and 4, smooth
  lighting on and off, anaglyph on, **VBOs on and off**.
- For each pose: screenshot with the setting off and on, saved as
  `.cache/chunk-renderer/<milestone>/<pose>-{vanilla,region}.png`, compared with ImageMagick
  `compare -metric AE` (exact for milestones 1, 2 and 4; reported pixel count and maximum channel
  delta for milestone 3).
- Behaviour checks: F3 `C:` counts unchanged; entity and block-entity culling still hides the same
  entities; F3+A, render distance changes, resource-pack reload and toggling the setting mid-game
  neither crash nor leave holes; HUD, nametags and menu font draw correctly afterwards.
- Performance: `perf` frame-phase CSV and F3 FPS at fixed poses, setting off and on, VBOs on and off.
- Restore settings, inventory, camera and module state afterwards, per `AGENTS.md`.

## 6. Milestones

Each milestone builds with `./gradlew formatKotlin build`, ships behind the setting (default off),
and has its own native check.

| # | Milestone | What changes | Verification | Effort |
| --- | --- | --- | --- | --- |
| 1 | Region store, vanilla format, per-section draws | Setting and mode latch; the four seams; `RegionStore` + GL `PageBuffers`; meshes copied byte-for-byte into pages; draw with vanilla's fixed-function pointers, one `glDrawArrays` per section at its page offset with vanilla's `preRenderChunk` translate and section matrix | Core tests for allocation and stale tokens; native screenshots exactly equal; toggling and reloads; works with VBOs off | 3-4 days |
| 2 | Multi-draw (built, section 9) | On upload, rewrite positions to region-relative floats (section offset added during the copy); one translate per region; `DrawListBuilder` runs and one `glMultiDrawArrays` per page per layer; ordered translucent runs | Order tests; screenshots equal or sub-pixel at edges (the per-section `1.000001` scale is dropped); measure Apple quad cost | 2 days |
| 3 | Compact format and shader | `SectionMeshEncoder` 20-byte format; GLSL 1.20 program; VAOs where present; state restore | Encoder round-trip tests; screenshot diffs within a stated bound for every fog mode, mipmap level and cutout layer; GUI after world | 4-6 days |
| 4 | Face culling | Buckets and plane bounds in the encoder; conservative skips in the draw list | Culling tests; screenshots exactly equal to milestone 3; vertex-count drop recorded | 1-2 days |
| 5 | Off-thread encoding and upload budget | Encode on workers; render thread only uploads; page stats on F3 | Frame-phase numbers with 1 and 8 builder threads; no stalls on fast flight | 2 days |
| 6 | Default on | Parity sweep on macOS plus at least one Windows or Linux GPU; docs and `VALIDATION.md` | Full section 5 checklist | 2 days |

### Risks

- **Apple's Metal-backed GL may emulate `GL_QUADS` or multi-draw expensively.** Measured in
  milestone 2; the fallback is indexed triangles from one shared quad index buffer with
  `glMultiDrawElementsBaseVertex` (present on this Mac through `GL_ARB_draw_elements_base_vertex`).
- **Fixed-function fog may be per-vertex on some drivers and per-fragment on others.** The shader
  picks one (per-vertex fog factor, matching the common implementation); milestone 3 reports the
  difference instead of claiming bit-identity.
- **Display lists are already fast on some drivers (notably NVIDIA)**, and they are vanilla's
  default, so gains must be measured against both VBO modes.
- **Late or out-of-order uploads** (reused `RenderChunk`s, resorts racing rebuilds) are handled by
  the `CompiledChunk` token; tests cover it, and native fast flight exercises it.
- **Page fragmentation** with long sessions; tracked with page stats in milestone 5.
- **Windows and Linux are unprobed.** Run the probe there before milestone 3.

## 7. What was verified for this document

| Claim | How |
| --- | --- |
| Vanilla call order, containers, vertex format, upload path, lifecycle, fog and lightmap state | `javap -c -p` on `client-1.8.9-mcp.jar` (`.cache/chunk-renderer/javap/`) |
| `useVbo` defaults to false | `javap` of `GameSettings.<init>` |
| Artemis features and their seams; nothing patches the proposed seams | Graphify (`query`, `explain`, `path`) plus `rg` over `versions/1.8.9` and `core` |
| Pylon requests no GL version or profile | Pylon 0.3.3 sources jar, `GlSurface.configureContext` |
| macOS context and extensions | Native probe through Pylon's LWJGL 3 and SDL 3, `.cache/chunk-renderer/gl-probe-macos.log` |
| Windows/Linux contexts, Apple quad and multi-draw cost, fog per-vertex vs per-fragment, any FPS gain | **Assumed, not verified** |

## 8. Milestone 1: what was built and verified

### Built

- **Setting.** `OptimizationsMod.terrainRenderer` ("Region Terrain Renderer", Chunk Building,
  default off), `TERRAIN_RENDERER_VERSIONS = [1.8.9]`, gate `terrainRendererActive`. The GL check
  (OpenGL 1.5, and 1.4 or `GL_EXT_multi_draw_arrays`) is in `Minecraft189RegionRenderer`, read once
  from `GLContext.getCapabilities()`.
- **Core.** `terrain/render/PageBuffers` (port) and `RegionStore`: regions of 8 x 4 x 8 sections
  keyed on the world grid, a list of pages per region (1 MiB, or exactly the aligned mesh size for
  one larger mesh), first-fit allocation with coalescing free lists, empty pages deleted (a page
  emptied by a replacement is kept until the new mesh is placed, so a same-region reupload reuses
  it), regions dropped with their last page. Sizes are aligned to the 28-byte stride, so every
  offset is a whole vertex. Allocations are tagged with the `CompiledChunk` token; `current` returns
  one only for the caller's token. A same-region, same-size reupload (a translucent resort) is
  written in place. Milestone 1 takes raw `ByteBuffer`s; `EncodedMesh` arrives with milestone 3.
- **1.8.9 patches.** Applied in the order of `Injectors.kt`:
  1. `RenderGlobalTerrainInjector.renderBlockLayer`: `ChunkRenderContainer.addRenderChunk` becomes
     the static `addRenderChunk(container, section, layer)` (same stack effect); before the private
     `renderBlockLayer(layer)` call, `drawRegionLayer(renderContainer, layer)` returns true to jump
     over it. The jump target gets an `F_SAME` frame, which the edit only inserts after checking no
     local is stored between the previous frame and the call and that the call is outside any try
     block.
  2. `ChunkRenderDispatcherInjector.uploadChunk`: right after the `isCallingFromMinecraftThread`
     branch, `uploadToRegions(layer, worldRenderer, renderChunk, compiledChunk)` returns true to jump
     to the existing join label (which already has a frame) before `setTranslation(0, 0, 0)` and
     `Futures.immediateFuture`. The edit asserts both private uploads sit between the branch and
     that join, and that the branch ends in the immediate future.
  3. `RenderChunkInjector.deleteGlResources` HEAD: free the section's allocations and remember it
     (weakly) so a queued upload that runs after deletion is dropped instead of leaking.
  4. `RenderGlobalTerrainInjector.loadRenderers` HEAD (before its `theWorld == null` return): clear
     every page and latch the mode. `setupTerrain` HEAD reloads when the gate and the latch differ.
  These live in a new `RenderGlobalTerrainInjector` rather than `RenderGlobalInjector`, so this
  work touches no line of that file.
- **Draw.** `Minecraft189RegionRenderer.drawLayer`, in region mode only: `enableLightmap`, enable
  the vertex, texcoord 0, texcoord 1 and colour arrays as vanilla's VBO path does, then per section
  in vanilla's order whose allocation matches `renderChunk.compiledChunk`: `pushMatrix`,
  `renderContainer.preRenderChunk`, `multModelviewMatrix`, bind the page and set vanilla's four
  pointers when the page changes, `glDrawArrays(GL_QUADS, offset / 28, bytes / 28)`, `popMatrix`.
  Afterwards `GL_ARRAY_BUFFER` 0, `resetColor`, the arrays disabled in `BLOCK`'s element order with
  the client-active texture back on unit 0, `disableLightmap`. No program or vertex array object is
  touched.

### Known limits of milestone 1

- An allocation is reclaimed by the section's next upload of that layer, by `deleteGlResources` or
  by `loadRenderers`. A layer that a rebuild no longer produces keeps its stale (never drawn) mesh
  until then: at most one per layer per section.
- An upload from an older compile that runs after a newer one replaces it and leaves that layer
  undrawn until the next rebuild. Vanilla has the same race but draws the stale mesh instead.
- No draw-call reduction yet: this milestone moves storage only. Gains start with milestone 2.

### Verification

| Check | Result | Evidence (`.cache/region-renderer-m1/`) |
| --- | --- | --- |
| `./gradlew formatKotlin build` | Passed | `build.log` |
| `RegionStoreTest`: allocation, alignment, coalescing (both directions), page addition and deletion, oversized pages, region grid incl. negatives, stale tokens, late uploads, in-place resorts, repositioned sections, empty meshes, clear, 5000-step random churn (disjoint allocations, no empty page survives) | 14 tests passed | `core-test.log` |
| Full 1.8.9 injector list on the unsigned client (`bfr`, `bho`, `bht`, `bhs`): marker idempotence, raw-edit idempotence with the marker stripped, `CheckClassAdapter.verify` | All passed | `inject.log`, `patched/*.diff`, `harness/` |
| HotSpot type-checking (StackMapTable) verification of patched `bfr`, `bho`, `bht`, without fail-over to the old verifier | Passed | `hotspot-verify.log`, `hotspot-verify-summary.log` |
| Native smoke: `runClient` with the setting off loads a world and renders for about 20 s | No transformation, linkage or verify errors in the log | `native-smoke-vanilla-mode.log` |
| Native, one pose, Use VBOs **off** (flat world, time and weather frozen, clouds off, F1): region on vs on across a reload, and vanilla vs vanilla with no reload | Both exactly equal (0 pixels) | `native/2026-12-17_19.52.18.png`, `19.53.53.png`; `19.52.48.png`, `19.53.24.png` |
| Same pose: region on vs vanilla | **9 pixels differ, each by 1/255 in one channel**, all inside overlapping stained glass | `native/19.52.18.png` vs `19.52.48.png` |
| Vanilla vs vanilla across a reload (the baseline that decides whether those 9 pixels are the renderer's) | **Inconclusive**: the camera turned when the menu closed, so the frame is a different pose | `native/19.54.24.png` |
| Mid-game toggle on and off (four reloads through the mode latch) | Worked, terrain redrawn each time, no errors in the log | `native/latest.log` |
| Use VBOs on; F3+A key; render-distance change; more poses | **Not run** (F3+A cannot be sent by the automation; it calls the same `loadRenderers` as the toggle) | none |

Region mode draws natively with Use VBOs off and survives mid-game toggles. Exact parity is not yet
established: the 9 one-step differences in translucent glass still need a vanilla-vs-vanilla
baseline across a reload (translucent resorting may itself vary), and Use VBOs on, a
render-distance change and further poses are still to check.

## 9. Milestone 2: what was built and verified

### Built

- **Region-relative positions.** On the render-thread upload, `RegionVertices.copyRegionRelative`
  (core) copies the mesh into a reused native-order direct buffer and adds the section's offset in
  its region (`RegionStore.sectionOffsetX/Y/Z`: 0 to 112 on X and Z, 0 to 48 on Y) to each vertex's
  three position floats. Colour, UV and lightmap bytes are copied unchanged, and the format stays
  vanilla's 28-byte `BLOCK`. The worker's `WorldRenderer` buffer is not written. (Its
  `duplicate()` resets the byte order, so the adapter sets native order before reading floats.)
- **Region origins.** Each `RegionStore` region records its corner in blocks
  (`regionOriginX/Y/Z`, floored for negative sections), exposed as `Allocation.regionX/Y/Z`.
- **`DrawListBuilder` and `DrawRuns` (core).** `begin(layer, cameraX, cameraY, cameraZ)`,
  `add(section, token)` in vanilla's order, `finish(out)`. A run is one page plus its region origin
  minus the camera, computed in double and stored as float as `preRenderChunk` does. Consecutive
  sections on the same page join one run, and any page change starts a new one, even back to an
  earlier page, so draw order is exactly `add` order. Inside a run, a draw that starts where the
  previous draw ends is extended instead of added. That draws the same vertices in the same order
  with fewer entries. Sections whose allocation was not built for their current `CompiledChunk` are
  skipped. The arrays grow and are reused, so a warm frame allocates nothing.
- **Camera.** `RenderGlobalTerrainInjector.setupTerrain` also replaces the single
  `renderContainer.initialize(x, y, z)` call with a static callback (same stack effect) that records
  the camera and then calls `initialize`. Region origins are therefore relative to exactly the
  doubles vanilla's per-section translate uses, with no reflection on the container's private
  fields.
- **Draw.** `Minecraft189RegionRenderer.draw`: `enableLightmap` and vanilla's four client arrays as
  before, then per run: bind the page, set the four pointers, `pushMatrix`, one `translate` to the
  run origin, one `GL14.glMultiDrawArrays(GL_QUADS, firsts, counts)` from reused direct
  `IntBuffer`s (a run with one draw uses `glDrawArrays`), `popMatrix`. Afterwards it does the same
  teardown as milestone 1: `GL_ARRAY_BUFFER` 0, `resetColor`, the arrays disabled in `BLOCK` order,
  `disableLightmap`. This happens even when no run draws, so the state matches vanilla's VBO path.
  No shader program or VAO is touched. Without OpenGL 1.4 (the gate also accepts
  `GL_EXT_multi_draw_arrays`, which LWJGL's `GL14` cannot call) each run becomes a `glDrawArrays`
  loop. `-Dartemis.terrain.multiDraw=false` forces that loop, to measure what multi-draw saves.
- **Dropped:** vanilla's per-section `translate(-8) scale(1.000001) translate(8)` seam-hiding
  matrix (`RenderChunk.multModelviewMatrix`). Without it, pixels at section seams may differ from
  vanilla by sub-pixel amounts. Positions near the far side of a region carry float rounding of
  about 7.6e-6 blocks, compared with vanilla's section-local floats. Milestone 3's shader is
  planned to reapply the scale.

Per frame and layer, GL calls drop from about 10 per visible section (vanilla VBO) or about 6
(milestone 1) to about 10 per run. Most layers have one run per region in view. TRANSLUCENT can
have more, because back-to-front order alternates between regions.

### Known limits (carried over)

Milestone 1's limits in section 8 still apply. A layer a rebuild no longer produces keeps its
stale, undrawn allocation until the next upload, deletion or reload. A late upload from an older
compile replaces a newer one. Neither is in milestone 2's code path, and both need a hook on
`RenderChunk.setCompiledChunk`, so they are left for milestone 5's upload work.

### Verification

| Check | Result | Evidence (`.cache/region-renderer-m2/`) |
| --- | --- | --- |
| `./gradlew formatKotlin build` | Passed | `build.log` |
| `DrawListBuilderTest` (7): add order on one page with contiguous draws joined, TRANSLUCENT back-to-front across a region boundary, interleaved regions breaking runs at every page change, a page change inside one region, stale, null-token, other-layer and unknown sections skipped, empty layer, origins for negative regions and large camera coordinates (double then float), array reuse and growth past 600 runs, misuse | Passed | Gradle test report |
| `RegionVerticesTest` (4): positions offset in both byte orders with every other byte unchanged, source position honoured, bad input rejected, section offsets plus region origins equal `section * 16` from -20 to 20 | Passed | Gradle test report |
| `RegionStoreTest` (14, milestone 1; `FakePages` moved to its own test file) | Passed | Gradle test report |
| Full 1.8.9 injector list on the unsigned client (`bfr`, `bho`, `bht`, `bhs`): marker idempotence, raw-edit idempotence with the marker stripped, `CheckClassAdapter.verify`; `setupTerrain` now calls `initializeContainer` in place of `bfq.a(DDD)V` | All passed | `inject.log`, `patched/`, `harness/` |
| HotSpot type-checking verification (new format, no fail-over) of patched `bfr`, `bho`, `bht` | Passed | `hotspot-verify.log`, `hotspot-verify-summary.log` |
| Native: `runClient` loaded the world, and someone at the machine switched the setting on and quit about 22 s after joining | No errors, linkage or verify failures in the log. **Nothing visual was checked** | `native-smoke-vanilla-mode.log` |
| FPS (vanilla with VBOs off and on, `multiDraw=false`, milestone 2), screenshot parity, VBOs on and off, mid-game toggle, F3+A, render-distance change, Apple `GL_QUADS` and multi-draw cost | **Not run** | none |

So the multi-draw path is verified to compile, patch and verify, and the ordering and run logic
is unit-tested. Its pixels, its GL state on a real driver and its speed are **assumed**. The FPS
question from milestone 1 (a 2 to 3x gain reported for a path that still drew per section) is
still open. The likeliest explanation remains that the comparison used vanilla's default Use VBOs
off (display lists) on Apple's Metal-backed GL. The checks below would settle it.

### Native checks still to run

1. Fixed pose: flat or plains world, `/gamerule doDaylightCycle false`, `/weather clear`, clouds
   off, F1, one F3 reading after 10 s still. Only "Region Terrain Renderer" changes between runs.
2. F3 FPS for: Use VBOs off, setting off. Use VBOs on, setting off. Setting on with
   `-Dartemis.terrain.multiDraw=false` (closest to milestone 1's per-section draws). Setting on.
3. F2 screenshots with the setting off and on, with VBOs off and on, compared with
   `compare -metric AE` (ImageMagick). Expect 0 or a few seam pixels. Also take vanilla against
   vanilla across a reload, to settle milestone 1's 9 translucent pixels.
4. Mid-game toggle, F3+A, a render-distance change, and stained glass seen through water across a
   region boundary (X or Z a multiple of 128).
5. Restore options and `Artemis/settings/Optimizations.config` afterwards.

## 10. Related: HUD and text caching (1.8.9)

Two other 1.8.9 rendering paths, separate from the terrain renderer, change GL state behind
`GlStateManager`'s cache and must keep it in step. The text mesh cache records `FontRenderer` glyphs
into display lists: it forgets the cached texture binding and colour before `glNewList` (so the first
bind and the base colour are recorded) and after every replay (so the next vanilla call is issued),
and never records while a list is open or while a needed glyph texture is unloaded. HUD caching
renders the vanilla overlay and the Artemis HUD into framebuffers with premultiplied alpha and
composites them inside `glPushAttrib`/`glPopAttrib` with raw GL, so the state before the composite
returns exactly. The full contract is in [OPTIMIZATIONS.md](OPTIMIZATIONS.md#hud--text).
