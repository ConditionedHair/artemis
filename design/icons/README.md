# Artemis icon concepts

SVG design sources and bundled raster assets. No runtime UI code changes.

Approved theme: near-black (#101010) background, charcoal (#202020) cards, white (#ffffff) outline icons, and neutral grey secondary text. No blue accents. Enabled toggles use a white track with a dark thumb, while disabled toggles use a grey track with a white thumb. SVGs inherit currentColor from their container.

19 original SVGs: three launcher alternatives, all 15 registered modules, and a settings cog.

Recommended launcher: modules-grid. Alternatives: artemis-bow for branding, hud-frame for a dedicated HUD editor rather than the module catalogue.

24 × 24 viewBox, 1.75-unit strokes, square caps and angular joins, currentColor, no external dependencies. Use 18–24 px for module icons and 16–20 px for cogs, subject to in-game rasterisation checks. Keep the cog hit target at least 28 × 28 logical units, show a Settings tooltip, and preserve a distinct toggle action.

Open preview.html for the full set. Toggle buttons in the preview are illustrative only. SVGs are design sources, not an assertion that the Minecraft renderer supports SVG directly. The bundled PNG atlas provides raster assets for runtime integration.

Regenerate SVGs and this preview documentation with `python3 design/icons/generate.py` from the project root.

## Bundled atlas

Run `python3 design/icons/rasterize.py` from the project root. Requires installed `rsvg-convert` and ImageMagick `magick`, with no Python dependencies. This does not import `generate.py` or modify SVG sources.

Output: `src/main/resources/module-icons.png`, a transparent 1824 × 96 RGBA PNG. Each 96 × 96 cell renders the 24 × 24 art at 4×. A temporary stylesheet explicitly sets `currentColor` to white, including the filled ping dot. PNG metadata is stripped for deterministic output with the same tool versions.

Left-to-right cell order (zero-based index):

```text
0 modules-grid
1 artemis-bow
2 hud-frame
3 armor
4 cps
5 fov
6 fps
7 gps
8 item-physics
9 keystrokes
10 old-animations
11 optimizations
12 ping
13 potions
14 reach
15 toggle-sprint
16 mouse-delay-fix
17 windowed-fullscreen
18 settings
```

Cell `i` occupies pixels `[96*i, 96*(i+1))` horizontally and `[0, 96)` vertically. Generation validates atlas dimensions, transparent pixels and opaque white pixels in every cell, and requires all visible pixels to be white. Anti-aliasing is represented by partial alpha, not grey RGB.

Check reproducibility by running the rasterizer twice and comparing `shasum -a 256 src/main/resources/module-icons.png` after each run.
