#!/usr/bin/env python3
"""Build and validate the white, transparent module icon atlas using CLI tools."""

from pathlib import Path
import shutil
import subprocess
import tempfile


ICONS = (
    "modules-grid", "artemis-bow", "hud-frame", "armor", "cps", "fov",
    "fps", "gps", "item-physics", "keystrokes", "old-animations",
    "optimizations", "ping", "potions", "reach", "toggle-sprint",
    "mouse-delay-fix", "windowed-fullscreen", "settings", "mouse-strokes",
)
CELL_SIZE = 96
SOURCE = Path(__file__).resolve().parent
OUTPUT = SOURCE.parents[1] / "src/main/resources/module-icons.png"


def run(*args):
    return subprocess.run(args, check=True, stdout=subprocess.PIPE).stdout


def validate(atlas):
    width = len(ICONS) * CELL_SIZE
    dimensions = run("magick", "identify", "-format", "%w %h", str(atlas))
    if dimensions != f"{width} {CELL_SIZE}".encode():
        raise ValueError(f"Unexpected atlas dimensions: {dimensions!r}")
    pixels = run("magick", str(atlas), "-depth", "8", "rgba:-")
    if len(pixels) != width * CELL_SIZE * 4:
        raise ValueError("Unexpected RGBA byte count")
    for index, name in enumerate(ICONS):
        transparent = opaque = visible = 0
        for y in range(CELL_SIZE):
            for x in range(index * CELL_SIZE, (index + 1) * CELL_SIZE):
                offset = (y * width + x) * 4
                red, green, blue, alpha = pixels[offset:offset + 4]
                if alpha == 0:
                    transparent += 1
                else:
                    visible += 1
                    if (red, green, blue) != (255, 255, 255):
                        raise ValueError(f"{name}: non-white visible pixel")
                    if alpha == 255:
                        opaque += 1
        if not transparent or not opaque or not visible:
            raise ValueError(f"{name}: expected transparent and opaque white pixels")
        print(f"{index:2}: {name}: {visible} white pixels, {transparent} transparent")


def main():
    for tool in ("rsvg-convert", "magick"):
        if shutil.which(tool) is None:
            raise SystemExit(f"Required executable not found: {tool}")
    with tempfile.TemporaryDirectory(prefix="artemis-icons-") as directory:
        temporary = Path(directory)
        stylesheet = temporary / "white.css"
        # Both stroke and the filled ping dot inherit this explicit currentColor.
        stylesheet.write_text("svg { color: #ffffff !important; }\n", encoding="utf-8")
        cells = []
        for name in ICONS:
            cell = temporary / f"{name}.png"
            run("rsvg-convert", "--stylesheet", str(stylesheet),
                "--width", str(CELL_SIZE), "--height", str(CELL_SIZE),
                "--output", str(cell), str(SOURCE / f"{name}.svg"))
            cells.append(str(cell))
        atlas = temporary / "module-icons.png"
        run("magick", *cells, "+append", "-strip", "-depth", "8",
            "-define", "png:color-type=6", "-define", "png:exclude-chunks=date,time",
            str(atlas))
        validate(atlas)
        OUTPUT.parent.mkdir(parents=True, exist_ok=True)
        OUTPUT.write_bytes(atlas.read_bytes())
    print(f"Wrote {OUTPUT}: {len(ICONS) * CELL_SIZE}x{CELL_SIZE} RGBA")


if __name__ == "__main__":
    main()
