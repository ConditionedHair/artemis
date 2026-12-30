# Vanilla 1.8.9 frame order

Read from `client-1.8.9-mcp.jar` with `javap`. Graphify does not index vanilla classes, so this records the order that Artemis's world and GUI drawing depends on. Artemis does not change terrain rendering. OptiFine does, so check its classes separately. Notes on chunk building, uploads and the vertex format are in commit `a76bdb8`.

`EntityRenderer.renderWorldPass(int pass, float partialTicks, long finishTime)`:

1. Camera, frustum, sky, clouds and fog. `GL_CULL_FACE` is on from here.
2. `RenderGlobal.setupTerrain` finds the visible sections and `updateChunks` runs queued uploads.
3. Opaque terrain: `SOLID` without alpha test, then `CUTOUT_MIPPED` and `CUTOUT` with it. Ends with `GL_FLAT` shading and `alphaFunc(GL_GREATER, 0.1)`.
4. Entities and block entities, the selection box, block damage, particles, weather and the world border.
5. `TRANSLUCENT` terrain, blended and without depth writes. Depth writes and `GL_FLAT` are restored afterwards.
6. The hand.

`EntityRenderer.updateCameraAndRender` then draws the overlay with `GuiIngame.renderGameOverlay` and the open screen. `RenderGuiEvent` fires at its return, so Artemis's GUI is on top of both.

## State to know about

- `setupFog` also enables `COLOR_MATERIAL`. With `GL_NV_fog_distance`, which Apple silicon has under Pylon, fog is radial. Elsewhere it uses eye-plane depth.
- `enableLightmap` changes the lightmap unit's texture matrix and returns to unit 0.
- `GameSettings.useVbo` is off by default, so vanilla draws terrain with display lists.
