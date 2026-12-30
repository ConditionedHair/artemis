# Freelook

Hold a key, Left Alt by default, to look around while your player keeps facing the same way. Movement, targeting and what the server sees stay with the player. Letting go returns to the perspective you had.

Some servers forbid freelook. Check their rules before enabling it.

| Setting | Effect |
| --- | --- |
| Freelook Key | The key to hold or press |
| Press to Toggle | One press starts, the next one stops |
| Perspective | Behind, Front or First Person while looking |
| Smooth Camera | The camera moves out from the player instead of jumping. Only when starting from first person |
| Invert Horizontal, Invert Vertical | Reverse an axis, on top of Minecraft's own mouse settings |

Mouse sensitivity and Minecraft's cinematic camera apply as usual. Freelook ends when a screen opens, the mod is turned off, you leave the world, or you spectate through another entity. F5 does nothing while it is active.

## How it works

`FreelookMod` in `core` owns the key, the settings and a `FreelookSession` with the camera's own yaw and pitch. `GameCamera` gives it the player's rotation and the perspective. Hooks go through `VanillaOverrides`: `turnCamera`, `cameraRotation` and `cameraDistanceScale`.

| Purpose | 1.8.9 | 1.21.10 |
| --- | --- | --- |
| Take the mouse movement | `Entity.setAngles` HEAD, cancelled for the local player | `Entity.turn` HEAD, cancelled for the local player |
| Turn the camera | `beginView` and `endView` around the methods below | `Camera.setup`, the arguments of the first two `setRotation` calls |
| Smooth Camera | The distance in `EntityRenderer.orientCamera` | The argument of `Camera.getMaxZoom` |

1.8.9 has no camera object, so each method reads the viewer's rotation itself. `Minecraft189Freelook` gives the player the camera's rotation at HEAD and restores it at RETURN of:

- `EntityRenderer.orientCamera`: the view.
- `EntityRenderer.updateFogColor`: the sunrise tint.
- `RenderGlobal.setupTerrain`: which chunks are visible. It rebuilds the list when the rotation changes.
- `ActiveRenderInfo.updateRenderInfo` and `RenderManager.cacheActiveRenderInfo`: particles and name tags that face the camera.

These methods must not call each other, because only one rotation is kept. The player model and targeting are read outside them, so they keep the real rotation.

F5 is not hooked. `FreelookMod` sets its perspective again at the end of the tick that handled the key, before a frame is drawn. A key release is also checked every tick, because 1.21.10 raises no `KeyReleaseEvent` while a screen is open.
