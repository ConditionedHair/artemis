# Waypoints

Status: design approved in conversation 2026-12-27, with "however Lunar does it" as the answer on beams.

## Intent

Mark a place, then see where it is and how far away, to get back to bases, portals and deaths.

**Goals:** one `core` mod for 1.8.9 and 1.21.10, with as little version code as possible.

**Non-goals:** waypoints from chat, Direction HUD markers, a minimap, sharing, server-sent waypoints and Hypixel-specific waypoints.

**It has failed if** waypoints from one world or server appear in another, a label drifts from its position as the camera moves, or a failed read erases saved waypoints.

## Provenance

Lunar Client is a behaviour reference only, taken from its public articles and developer documentation. No decompiled Lunar source was read or used. The code, layout, colours and icons are Artemis's own.

Public material does not say whether waypoint beams are hidden by terrain. The developer documentation says server-placed beams show through blocks, so these do too. This is an inference.

## Approaches

| Approach | Trade-off |
| --- | --- |
| **Project onto the finished frame (chosen)** | Shared drawing, visible through terrain. Each version supplies only its camera |
| Draw in the world | Terrain can hide beams, but each version needs its own render pass and state handling |

## Behaviour

- **Create:** N opens a form with the name, dimension, coordinates, beam, label and colour. It starts at the player's position. The key can be changed.
- **Manage:** the mod's settings list the current world's waypoints, with edit, show or hide, and delete.
- **Display:** a label with the name and distance in metres, and a vertical beam. Labels keep one size at any distance.
- **Scope:** a waypoint shows only in the server or singleplayer world, and the dimension, where it was made.
- **Death:** an option, off by default, keeps one waypoint at the latest death in each world.
- **Settings:** beam, distance, label background, border, padding, scale and maximum distance.
- Waypoints are hidden with F1 and while an Artemis screen is open.

## Seams

- `GameObservations.camera` returns the position and combined view and projection matrix of the last world frame.
- `GameObservations.worldId` identifies the server address or the singleplayer save folder. It is null when neither is known, and then nothing is saved or shown.
- `core` owns projection, clipping, storage, drawing, the form and the list.

## Left to the builder

File layout inside the mod package, the storage format, and the exact spacing of the form.
