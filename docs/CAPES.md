# Capes

Shows the OptiFine capes players have bought, on yourself and on others, without OptiFine
installed. Independent implementation; [CaelTheColher/Capes](https://github.com/CaelTheColher/Capes)
was a behavioural reference only, and no source is copied from it.

Open Right Shift, choose Mods, then enable **Capes**. The mod is off by default.

OptiFine users already see your OptiFine cape while you play on Artemis: OptiFine asks its own
server for a cape by username and does not check which client that player uses. This mod does the
same lookup, so you see them too. Buying, editing or moving a cape still happens through OptiFine.

## Controls

- **OptiFine Capes** shows OptiFine capes. They replace a Mojang cape on the same player.
- **Elytra Texture** (1.21.10 only) uses the cape's elytra artwork when it has any. When off, the
  elytra looks as it would without this mod.

Minecraft's own Cape skin setting and invisibility still apply. Players without an OptiFine cape
keep their vanilla one.

## Privacy

While the mod is on, the username of each player whose cape is about to be drawn, including yours,
is sent to `http://s.optifine.net/capes/<name>.png`. The connection is not encrypted: the server
did not answer over HTTPS when checked on 2026-12-23. Nothing is sent while the mod is off.

## Implementation

- `core.cape.CapeStore` holds one entry per exact username. Lookups run on two daemon threads and
  textures are uploaded on the game thread at the next tick. Names outside `[A-Za-z0-9_]{1,16}`,
  such as many server NPCs, are never sent.
- The downloaded file, or its absence, is kept for the session. A network failure or server error
  retries after one minute. Responses over 4 MiB, images over 2048x1024 and invalid PNGs count as no cape.
  So does a failed texture upload, which is not retried until the game restarts.
- `CapeImage` pads OptiFine's 46x22-style images to the 64x32 layout at the same scale. As in
  OptiFine, an image wider than the padded height contains elytra artwork.
- Leaving a world or turning the mod off releases every cape texture through
  `GamePlatform.releaseTexture`, cancels queued lookups and discards late results.
- **1.8.9:** `AbstractClientPlayer.getLocationCape` passes its result through the mod. A released
  location is pointed at the shared missing texture, because `TextureManager.deleteTexture` keeps
  the old texture object, and its pixels, in its map.
- **1.21.10:** `AbstractClientPlayer.getSkin` returns a skin with the replaced cape. Vanilla's
  frames declare the player dead after the first branch, so the injector marks it live again before
  reading it at the return. A null elytra lets vanilla fall back to the cape texture under its own
  Cape setting. `CapeLayer.submit` draws Artemis textures with `entityCutoutNoCull`, because vanilla's
  `entitySolid` paints transparent pixels; vanilla capes keep `entitySolid`.

## Verification

Checked in-game on 2026-12-23 on macOS arm64, in single-player with a public OptiFine cape owner's
name. Screenshots, logs and probes are under `.cache/capes/native/`.

- **1.8.9:** cape in third person, mod off and on again, invisibility, leaving and rejoining a world.
- **1.21.10:** cape in third person, glowing outline, Elytra Texture on and off, mod off and on again,
  invisibility, leaving and rejoining a world, and a synthetic see-through cape served by a local proxy.
- The proxied 1.21.10 run made one request for its player.

Not checked: other players on a server, a player who also has a Mojang cape, Minecraft's Cape
setting, a cape in the inventory preview from behind, and whether rejoining a world reuses the
downloaded file.
