from pathlib import Path
import math
import html
import xml.etree.ElementTree as ET

OUT = Path(__file__).parent
icons = {
    'modules-grid': ('Modules', '<rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/>'),
    'artemis-bow': ('Artemis bow', '<path d="M6 3Q23 12 6 21L11 12Z M3 12H21 M17 8L21 12 17 16"/>'),
    'hud-frame': ('HUD editor', '<path d="M8 3H3V8 M16 3H21V8 M21 16V21H16 M8 21H3V16"/><rect x="7" y="8" width="10" height="3"/><path d="M7 15H12"/>'),
    'armor': ('Armor', '<path d="M8 3L3 6 5 11 7 10V21H17V10L19 11 21 6 16 3 14 6H10Z"/>'),
    'cps': ('CPS', '<rect x="6" y="5" width="12" height="17" rx="6"/><path d="M12 5V12H6 M12 2V1 M3 5L2 4 M21 5L22 4"/>'),
    'fov': ('FOV modifier', '<path d="M3 6V3H6 M18 3H21V6 M21 18V21H18 M6 21H3V18 M4 12Q12 3 20 12Q12 21 4 12Z"/><circle cx="12" cy="12" r="2"/>'),
    'fps': ('FPS', '<path d="M3 18V5H21V18Z M8 22H16 M12 18V22 M6 13L10 9 13 12 18 7"/>'),
    'gps': ('GPS', '<circle cx="12" cy="12" r="9"/><path d="M16 8L14 14 8 16 10 10Z M12 1V3 M12 21V23"/>'),
    'item-physics': ('Item physics', '<path d="M12 3L20 7V15L12 19 4 15V7Z M4 7L12 11 20 7 M12 11V19 M3 21H21"/>'),
    'keystrokes': ('Keystrokes', '<rect x="9" y="3" width="6" height="6"/><rect x="1" y="12" width="6" height="6"/><rect x="9" y="12" width="6" height="6"/><rect x="17" y="12" width="6" height="6"/><path d="M5 22H19"/>'),
    'old-animations': ('Old animations', '<path d="M10 4H14V13L20 16V20H4V16L10 13Z M2 7H6 M1 11H5 M18 5L21 8 18 11"/>'),
    'optimizations': ('Optimizations', '<path d="M14 2L4 14H11L10 22 20 10H13Z"/>'),
    'ping': ('Ping', '<path d="M3 9Q12 1 21 9 M6 13Q12 7 18 13 M9 17Q12 14 15 17"/><circle cx="12" cy="21" r="1" fill="currentColor" stroke="none"/>'),
    'potions': ('Potions', '<path d="M9 2H15 M10 2V8L5 17V21H19V17L14 8V2 M7 15H17 M10 18H11"/>'),
    'reach': ('Reach display', '<path d="M3 6V18 M21 6V18 M3 12H21 M7 8L3 12 7 16 M17 8L21 12 17 16"/>'),
    'toggle-sprint': ('ToggleSprint', '<circle cx="15" cy="4" r="2"/><path d="M10 21L13 15 9 11 12 7 16 11H20 M12 7L7 8 5 12 M9 11L6 17H2 M13 15H18L20 21"/>'),
    'mouse-delay-fix': ('MouseDelayFix', '<rect x="3" y="3" width="13" height="18" rx="6"/><path d="M9.5 3V9 M14 13L17 16 22 10"/>'),
    'windowed-fullscreen': ('Windowed fullscreen', '<rect x="2" y="3" width="20" height="18"/><path d="M2 8H22 M6 16V12H10 M14 17H18V13"/>'),
    'mouse-strokes': ('Mouse Strokes', '<rect x="10" y="3" width="11" height="18" rx="5.5"/><path d="M15.5 3V9 M3 7H6 M2 12H6 M3 17H6"/>'),
}
points = []
for i in range(6):
    for angle, radius in [(-12, 8), (-12, 10), (12, 10), (12, 8), (30, 8)]:
        a = math.radians(i * 60 + angle)
        points.append(f'{12 + radius * math.cos(a):.3f},{12 + radius * math.sin(a):.3f}')
icons['settings'] = ('Settings', '<path d="M' + 'L'.join(points) + 'Z"/><circle cx="12" cy="12" r="3"/>')

def svg(name, content, size=24):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="square" stroke-linejoin="miter" role="img" aria-label="{html.escape(name)}">{content}</svg>'

for key, (label, content) in icons.items():
    data = svg(label, content)
    ET.fromstring(data)
    (OUT / f'{key}.svg').write_text(data + '\n')

style = '''<style>
:root{color-scheme:dark;--ink:#ffffff;--muted:#a3a3a3;--panel:#202020;--accent:#ffffff}body{margin:32px;background:#101010;color:var(--ink);font:15px system-ui}h1{font-size:24px}h2{font-size:18px;margin-top:32px}svg{flex-shrink:0}.launchers{display:flex;gap:16px}.launcher{display:flex;align-items:center;gap:12px;padding:16px 24px;background:var(--panel);border:1px solid #383838}.grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;max-width:950px}.card{background:var(--panel);padding:18px}.name{display:flex;align-items:center;gap:12px}.name svg{color:var(--ink)}.actions{display:flex;align-items:center;justify-content:space-between;margin-top:24px}.cog{border:0;background:transparent;color:var(--ink);padding:8px;cursor:pointer}.cog:hover{color:var(--ink);background:#303030}.switch{width:34px;height:18px;background:#454545;border:0;padding:3px;cursor:pointer}.switch:before{content:'';display:block;width:12px;height:12px;background:var(--ink)}.switch.on{background:var(--accent)}.switch.on:before{margin-left:16px;background:#101010}.sheet{display:grid;grid-template-columns:repeat(6,1fr);gap:20px;max-width:950px}.sample{display:flex;align-items:center;gap:12px;font-size:13px}.sample svg{width:24px;height:24px}p{color:var(--muted)}
</style>'''
launchers = ''.join('<div class="launcher">' + svg(*icons[key]) + 'Modules</div>' for key in ['modules-grid', 'artemis-bow', 'hud-frame'])
keys = ['armor','cps','fov','fps','gps','item-physics','keystrokes','old-animations','optimizations','mouse-delay-fix','ping','potions','reach','toggle-sprint','windowed-fullscreen','mouse-strokes']
cards = ''.join('<div class="card"><div class="name">' + svg(*icons[key]) + html.escape(icons[key][0]) + '</div><div class="actions"><button class="cog" title="Settings" aria-label="' + html.escape(icons[key][0]) + ' settings">' + svg(*icons['settings'], size=20) + '</button><button class="switch' + (' on' if key in ['armor','item-physics','old-animations'] else '') + '" aria-label="Toggle ' + html.escape(icons[key][0]) + '" onclick="this.classList.toggle(\'on\')"></button></div></div>' for key in keys)
sheet = ''.join('<div class="sample">' + svg(*value) + value[0] + '</div>' for value in icons.values())
(OUT / 'preview.html').write_text('<!doctype html><html><head><meta charset="utf-8"><title>Artemis icon concepts</title>' + style + '</head><body><h1>Artemis icon concepts</h1><h2>Launcher options</h2><div class="launchers">' + launchers + '</div><h2>Module cards</h2><div class="grid">' + cards + '</div><h2>Icon sheet</h2><div class="sheet">' + sheet + '</div></body></html>')
(OUT / 'README.md').write_text('''# Artemis icon concepts

SVG design sources and bundled raster assets. No runtime UI code changes.

Approved theme: near-black (#101010) background, charcoal (#202020) cards, white (#ffffff) outline icons, and neutral grey secondary text. No blue accents. Enabled toggles use a white track with a dark thumb, while disabled toggles use a grey track with a white thumb. SVGs inherit currentColor from their container.

20 original SVGs: three launcher alternatives, all 16 registered modules, and a settings cog.

Recommended launcher: modules-grid. Alternatives: artemis-bow for branding, hud-frame for a dedicated HUD editor rather than the module catalogue.

24 × 24 viewBox, 1.75-unit strokes, square caps and angular joins, currentColor, no external dependencies. Use 18–24 px for module icons and 16–20 px for cogs, subject to in-game rasterisation checks. Keep the cog hit target at least 28 × 28 logical units, show a Settings tooltip, and preserve a distinct toggle action.

Open preview.html for the full set. Toggle buttons in the preview are illustrative only. SVGs are design sources, not an assertion that the Minecraft renderer supports SVG directly. The bundled PNG atlas provides raster assets for runtime integration.

Regenerate SVGs and this preview documentation with `python3 design/icons/generate.py` from the project root.

## Bundled atlas

Run `python3 design/icons/rasterize.py` from the project root. Requires installed `rsvg-convert` and ImageMagick `magick`, with no Python dependencies. This does not import `generate.py` or modify SVG sources.

Output: `src/main/resources/module-icons.png`, a transparent 1920 × 96 RGBA PNG. Each 96 × 96 cell renders the 24 × 24 art at 4×. A temporary stylesheet explicitly sets `currentColor` to white, including the filled ping dot. PNG metadata is stripped for deterministic output with the same tool versions.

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
19 mouse-strokes
```

Mouse Strokes uses a mouse silhouette with three motion trails, distinct from the CPS click rays and MouseDelayFix check mark.

Cell `i` occupies pixels `[96*i, 96*(i+1))` horizontally and `[0, 96)` vertically. Generation validates atlas dimensions, transparent pixels and opaque white pixels in every cell, and requires all visible pixels to be white. Anti-aliasing is represented by partial alpha, not grey RGB.

Check reproducibility by running the rasterizer twice and comparing `shasum -a 256 src/main/resources/module-icons.png` after each run.
''')
print(f'Generated and XML-validated {len(icons)} SVGs in {OUT}')
