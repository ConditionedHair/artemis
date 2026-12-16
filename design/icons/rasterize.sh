#!/bin/sh
# Rebuilds the icon PNGs in core/src/main/resources from the SVG sources here.
# Sheets are 96px cells appended left to right in filename order, which must
# match the UiIcon enum and the HudEditorScreen action order.
# Requires rsvg-convert and magick. Usage: rasterize.sh [output-dir]
set -eu
# Fix glob collation so cell order is byte order, whatever the caller's locale.
export LC_ALL=C
here=$(cd "$(dirname "$0")" && pwd)
out=${1:-"$here/../../core/src/main/resources"}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

sheet() {
	for svg in "$here/$1"/*.svg; do
		rsvg-convert -w 96 -h 96 --keep-aspect-ratio "$svg" |
			magick - -background none -gravity center -extent 96x96 "PNG32:$tmp/$(basename "$svg" .svg).png"
	done
	magick "$tmp"/*.png -background none +append +repage "PNG32:$out/$2"
	rm -f "$tmp"/*.png
}

sheet module module-icons.png
sheet hud-editor-actions hud-editor-actions.png
rsvg-convert -w 720 -h 720 "$here/brand/artemis-mark.svg" | magick - "PNG32:$out/artemis-mark.png"
rsvg-convert -w 96 -h 96 "$here/brand/artemis-mark.svg" | magick - "PNG32:$out/artemis-mark-small.png"
