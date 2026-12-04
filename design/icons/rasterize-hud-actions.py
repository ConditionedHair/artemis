#!/usr/bin/env python3
"""Build the small, coloured HUD editor toolbar atlas from its SVG sources."""

from pathlib import Path
import subprocess
import tempfile

SOURCE = Path(__file__).resolve().parent
OUTPUT = SOURCE.parents[1] / "src/main/resources/hud-editor-actions.png"
ICONS = ("hud-settings", "hud-trash")
CELL_SIZE = 96


def main():
    with tempfile.TemporaryDirectory(prefix="artemis-hud-actions-") as directory:
        cells = []
        for name in ICONS:
            cell = Path(directory) / f"{name}.png"
            subprocess.run([
                "rsvg-convert", "--width", str(CELL_SIZE), "--height", str(CELL_SIZE),
                "--output", str(cell), str(SOURCE / f"{name}.svg"),
            ], check=True)
            cells.append(str(cell))
        subprocess.run([
            "magick", *cells, "+append", "-strip", "-depth", "8",
            "-define", "png:color-type=6", "-define", "png:exclude-chunks=date,time",
            str(OUTPUT),
        ], check=True)
    print(f"Wrote {OUTPUT}: {len(ICONS) * CELL_SIZE}x{CELL_SIZE} RGBA")


if __name__ == "__main__":
    main()
