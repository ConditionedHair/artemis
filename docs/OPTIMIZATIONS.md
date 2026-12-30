# Performance

Artemis has no performance features of its own. Use OptiFine on 1.8.9 and Fabric mods on 1.21.10. Without them the game runs at vanilla speed. See [BUILDING.md](BUILDING.md#loaders) for starting a development client with either.

## What was removed

Entity, block entity and particle culling, chunk building and terrain rendering changes, HUD and text caching, and the FPS HUD's frame phases. Commit `a76bdb8` is the last one with that code and its notes.

## Chat (`Optimizations`)

`ChatMod` is shown as **Chat** and holds what is left of the old Optimizations mod.

| Setting | Key | 1.8.9 | 1.21.10 |
| --- | --- | --- | --- |
| Chat Background | `chatBackground` | Yes | Vanilla has Text Background Opacity |
| Chat Text Shadow | `textShadow` | Yes | Yes |

- **The ID stays `Optimizations`**, because it is also the settings file name.
- Keys of removed settings are ignored and stay in the file, so an older build still reads its own values.
- With the mod off, chat looks like vanilla.
