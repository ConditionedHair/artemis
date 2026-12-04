# Artemis drawn bow

Approved direction: an elegant warm-white recurve bow, taut string and a narrow lavender arrow pointing right. No moon, surrounding ring or celestial decoration.

- `artemis-mark.svg`: primary artwork, used by the startup splash.
- `artemis-mark-small.svg`: optically heavier strokes for menu and HUD editor chrome below 32 logical pixels.
- `src/main/resources/artemis-mark*.png`: transparent checked-in textures. The light splash uses a dark bow and deeper lavender arrow.

Regenerate from the repository root with Python 3 and librsvg installed:

```sh
python3 design/branding/rasterize.py
```

The client does not parse SVGs or invoke a rasterizer at runtime. The monochrome legacy `design/icons/artemis-bow.svg` remains a separate, unused module-atlas glyph, not the client brand.
