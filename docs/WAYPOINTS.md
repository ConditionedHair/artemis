# Waypoints

Marks places and shows where they are and how far away. Works on 1.8.9 and 1.21.10, and is off until enabled in the Modules screen.

## Use

- **Create:** press N, or use New waypoint in the mod's settings. The form starts at your position. The key can be changed.
- **Manage:** the settings list every waypoint in this world, in all dimensions, with show or hide, Edit and Delete. Delete asks once more.
- **Last death:** Waypoint at Last Death keeps one waypoint per world and moves it each time you die.
- Beams and labels show through terrain. They hide with F1, on any screen, in another dimension and beyond Maximum Distance.

## How it works

| Part | Does |
| --- | --- |
| `WaypointsMod` | Settings, the key, death tracking and when to draw |
| `WaypointStore`, `WaypointCodec` | `Artemis/waypoints.txt`, one tab-separated line per waypoint |
| `WaypointProjection` | World position to GUI position, with clipping at the near plane and window edges |
| `WaypointRenderer` | Beams, then labels, farthest first |
| `WaypointScreen`, `WaypointListSection` | The form and the list |

- Waypoints draw from `RenderGuiEvent`, below the Artemis HUD and above Minecraft's.
- `GameObservations.camera` is the camera of the last world frame, including view bobbing. 1.8.9 reads the matrices when `ActiveRenderInfo.updateRenderInfo` returns. 1.21.10 copies the projection that `GameRenderer.renderLevel` uploads and adds the camera rotation.
- `GameObservations.worldId` is `server/<address>` or `local/<save folder>`. It is null on LAN and Realms games without an address, where waypoints cannot be made.
- A line that cannot be read is kept and written back. If the whole file cannot be read, nothing is saved in that session, so the file is not overwritten.
- 1.21.10 reports a custom dimension as the Overworld, so its waypoints show in both.
- Resetting the mod's settings does not delete waypoints.

## Origin

Lunar Client's public articles were the reference for behaviour. No decompiled Lunar source was read or used, and the look is Artemis's own. That beams show through terrain is inferred from Lunar's developer documentation for server-placed beams.
