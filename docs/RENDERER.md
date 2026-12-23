# Region terrain renderer (1.8.9)

An optional replacement for vanilla's per-section terrain draw: Optimizations > Chunk Building >
**Region Terrain Renderer**, default **off**. It keeps section meshes in shared buffers by region and
draws each run of sections with one `glMultiDrawArrays`.

| Milestone | Status |
| --- | --- |
| 1. Region storage with vanilla's vertex format | Built. Draws in-game with Use VBOs off |
| 2. Region-relative positions and multi-draw | Built. Checked offline only: pixels and speed are **unverified** |
| 3. 20-byte vertex format and a GLSL 1.20 shader | Not started |
| 4. Skip face groups that point away from the camera | Not started |
| 5. Encode meshes on worker threads | Not started |
| 6. Default on, after a parity sweep on macOS and one Windows or Linux GPU | Not started |

Sodium and Carbon-Mod are design references only. No code is copied or translated from either.

## How it works

**Core** (`mod.impl.optimizations.terrain.render`) has no GL code:

- `RegionStore` groups sections into regions of 8 × 4 × 8 on a fixed world grid. Each region owns 1 MiB
  pages (larger for one oversized mesh), and each section layer is one contiguous first-fit allocation.
  Pages never grow or move, because macOS has no `glCopyBufferSubData`. Empty pages are deleted.
- Each allocation is tagged with the `CompiledChunk` it was built for and is drawn only while the
  section still has that object. A moved section or a late upload therefore never draws.
- `RegionVertices` copies vanilla's 28-byte vertices and makes their positions relative to the region.
- `DrawListBuilder` turns a layer's sections into runs, each on one page. A page change always starts a
  new run, so draw order is exactly the order sections were added, which translucency depends on.
- `PageBuffers` is the port the version implements.

**1.8.9** (`Minecraft189RegionRenderer`) uploads pages and draws. For each run it binds the page, sets
vanilla's four pointers, translates once to the region's origin and makes one draw call. Afterwards it
leaves the state vanilla's VBO path leaves, even when nothing was drawn. It uses no shader or vertex
array object. It needs OpenGL 1.5, plus 1.4 or `GL_EXT_multi_draw_arrays`. Without 1.4, or with
`-Dartemis.terrain.multiDraw=false`, each run is a loop of `glDrawArrays`.

### Hooks

All are idempotent and assert the instructions around them.

| Hook | Purpose |
| --- | --- |
| `RenderGlobal.renderBlockLayer` | Collects sections instead of calling `addRenderChunk`, then draws them in place of the private `renderBlockLayer`. The added jump target needs an `F_SAME` frame |
| `RenderGlobal.setupTerrain` | Reloads when the setting changed, and records the exact camera doubles passed to `renderContainer.initialize` |
| `RenderGlobal.loadRenderers` HEAD | Clears every page and latches the mode, before the `theWorld == null` return |
| `ChunkRenderDispatcher.uploadChunk`, render-thread branch | Takes the mesh, then jumps to vanilla's existing join label |
| `RenderChunk.deleteGlResources` HEAD | Frees the section, and remembers it so a queued upload is dropped |

The mode is latched at `loadRenderers` and never read mid-frame. Changing the setting reloads the
renderers before the next `setupTerrain`. While region mode is latched, vanilla's VBOs and display
lists stay empty, so meshes are not stored twice.

### What it must preserve

- `renderInfos` stays the only ordered list of visible sections. Entity culling and block entities read it.
- Meshes arrive through `uploadChunk` from any worker, with translucent quads already sorted.
- After opaque terrain, the GL state must be vanilla's. Particles, the GUI, nametags and the menu font
  trust `GlStateManager`'s cache and assume program 0, vertex array 0 and no bound array buffer.

### Known limits

- A layer that a rebuild no longer produces keeps its undrawn mesh until the next upload, deletion or
  reload.
- An upload from an older compile that runs after a newer one replaces it, and that layer stays
  undrawn until the next rebuild. Vanilla has the same race but draws the stale mesh.
- Vanilla scales each section by `1.000001` to hide seams, and milestone 2 drops that. Pixels at seams
  may differ slightly.

Both upload limits need a hook on `RenderChunk.setCompiledChunk`.

## OpenGL under Pylon

Pylon 0.3.3 requests no context version or profile. A probe on Apple silicon reported OpenGL **2.1**
with GLSL 1.20. It has `glMultiDrawArrays`, `GL_APPLE_vertex_array_object`,
`GL_ARB_draw_elements_base_vertex` and `GL_NV_fog_distance`. It has no OpenGL 3 features, indirect
draws, buffer copies or `GL_ARB_vertex_array_object`. Windows and Linux drivers normally answer with a
4.x compatibility profile, but that is **assumed, not probed**. Probe them before milestone 3.

## Plan for milestones 3 to 5

- **Vertex format, 20 bytes:** position as 3 × u16 in `[-8, 24)` at 1/2048 block, section index as u8,
  face bucket as u8, colour as 4 × u8, atlas UV as 2 × u16, lightmap as 2 × u8, and 2 bytes of padding.
  A mesh outside those ranges falls back to vanilla.
- **Shader:** `#version 120` with compatibility built-ins, so view bobbing and nausea still apply. It
  must reproduce the alpha test, linear and exponential fog, radial fog where
  `GL_FOG_DISTANCE_MODE_NV` is `GL_EYE_RADIAL_NV`, the lightmap's texture matrix and the `1.000001`
  scale. Without OpenGL 2.0, stay on milestone 2.
- **Face culling:** group axis-aligned quads by direction with their plane bounds, and skip a group
  exactly when `GL_CULL_FACE` would discard all of it. Never group translucent quads.
- **Off-thread encoding:** encode in `uploadChunk`'s worker branch, so the render thread only uploads.

Risks: Apple's driver may emulate `GL_QUADS` or multi-draw slowly, in which case use indexed triangles
from one shared index buffer. Fixed-function fog may be per vertex or per fragment, depending on the
driver. Display lists, vanilla's default, are already fast on some drivers, so compare against both
VBO modes.

## Verification

Offline, for milestones 1 and 2, the full 1.8.9 injector list patches the client idempotently, and both
ASM's and HotSpot's verifiers accept the result.

In-game, for milestone 1 with Use VBOs off and one pose: terrain drew, four mid-game toggles worked,
and 9 pixels in overlapping stained glass differed from vanilla by 1/255. Whether vanilla differs from
itself across a reload is not known, so exact parity is not established. A milestone 2 session ran
without errors, but nothing visual was checked.

Still to run:

1. Freeze time, weather and clouds, press F1 and hold one pose. Compare F2 screenshots with
   `compare -metric AE`, setting off and on, with Use VBOs off and on. Expect zero or a few seam pixels.
   Compare vanilla with vanilla across a reload as the baseline.
2. Record F3 FPS with the setting off, on, and on with `-Dartemis.terrain.multiDraw=false`, in both VBO modes.
3. Toggle mid-game, press F3+A, change render distance, fly fast across region borders (every 128
   blocks on X and Z), and look at stained glass through water across a border.
4. Check that entities, particles, the HUD, nametags and menus draw correctly afterwards.

## Would 1.21.10 benefit?

Vanilla 1.21.10 also draws terrain one section at a time: `GlCommandEncoder.executeDrawMultiple` is a
loop of single draws. In one scene on an M1 Pro at render distance 12, terrain took 18% of
render-thread time, about 0.6 ms a frame, so that is the most a region renderer could save there.
Measure at render distance 32 and on other drivers before deciding on a port.

## Vanilla terrain path

Read from `client-1.8.9-mcp.jar` with `javap`. Graphify does not index vanilla classes, so this is the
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
is **radial** on those drivers (including Apple silicon under Pylon) and eye-plane depth elsewhere.
It also enables `COLOR_MATERIAL` and fog. Terrain colour is vertex colour x atlas (unit 0, modulate)
x lightmap (unit 1, modulate), then alpha test (`GL_GREATER 0.1` for cutout layers; disabled for
SOLID), then fog.
