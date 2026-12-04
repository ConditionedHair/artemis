#!/usr/bin/env python3
"""Generate transparent branding textures using librsvg's rsvg-convert."""
from pathlib import Path
import subprocess

HERE = Path(__file__).resolve().parent
RESOURCES = HERE.parents[1] / "src/main/resources"

for name, size in (("artemis-mark", 720), ("artemis-mark-small", 96)):
    source = (HERE / f"{name}.svg").read_bytes()
    subprocess.run(
        ["rsvg-convert", "-w", str(size), "-h", str(size), "-o", str(RESOURCES / f"{name}.png")],
        input=source, check=True,
    )
    if name == "artemis-mark":
        light = source.replace(b"#edece8", b"#292a2b").replace(b"#afa9ec", b"#7f77dd")
        subprocess.run(
            ["rsvg-convert", "-w", str(size), "-h", str(size), "-o", str(RESOURCES / f"{name}-light.png")],
            input=light, check=True,
        )
