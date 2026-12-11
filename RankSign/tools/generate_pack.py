#!/usr/bin/env python3
"""
Erzeugt das RankSign-Resource-Pack (Tooltip-Hintergrund und -Rahmen pro Rangfarbe).

Aufruf:   python3 generate_pack.py [ausgabe.zip]
Ohne Abhaengigkeiten (nur Python 3). Eigene Farben: unten in COLORS ergaenzen
(Name nur a-z, 0-9, _), Skript neu starten und den Namen als "style" in der
config.yml des Plugins eintragen.

Aufbau der Sprites (Masse wie bei Vanilla-Tooltips, 100x100 Pixel, Nine-Slice):
  assets/ranksign/textures/gui/sprites/tooltip/<name>_background.png (+ .mcmeta)
  assets/ranksign/textures/gui/sprites/tooltip/<name>_frame.png      (+ .mcmeta)
Das Item-Component "tooltip_style" = ranksign:<name> verweist darauf.
"""
import json
import struct
import sys
import zlib
import zipfile

NAMESPACE = "ranksign"

# Wie stark die Rangfarbe den (sonst fast schwarzen) Hintergrund einfaerbt, 0.0 bis 1.0.
# Vanilla-Hintergrund ist (16, 0, 16). 0.25 = deutlich getoent, Text bleibt gut lesbar.
BG_STRENGTH = 0.25
BG_ALPHA = 240
BG_BASE = (16, 0, 16)

# Rahmen: oben in voller Rangfarbe, unten abgedunkelt (wie der Vanilla-Verlauf).
FRAME_BOTTOM_FACTOR = 0.5
FRAME_ALPHA = 255

# Minecraft-Chatfarben. Name -> Hex
COLORS = {
    "black": "#000000",
    "dark_blue": "#0000AA",
    "dark_green": "#00AA00",
    "dark_aqua": "#00AAAA",
    "dark_red": "#AA0000",
    "dark_purple": "#AA00AA",
    "gold": "#FFAA00",
    "gray": "#AAAAAA",
    "dark_gray": "#555555",
    "blue": "#5555FF",
    "green": "#55FF55",
    "aqua": "#55FFFF",
    "red": "#FF5555",
    "light_purple": "#FF55FF",
    "yellow": "#FFFF55",
    "white": "#FFFFFF",
}

SIZE = 100          # Sprite-Kantenlaenge wie Vanilla
BG_FIRST, BG_LAST = 8, 91      # gefuellter Bereich des Hintergrunds (inklusive)
FR_FIRST, FR_LAST = 9, 90      # 1-Pixel-Linie des Rahmens (inklusive)


def hex_to_rgb(value):
    value = value.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def png_bytes(width, height, pixels):
    """pixels: Liste von Zeilen, jede Zeile eine Liste von (r, g, b, a)."""
    raw = bytearray()
    for row in pixels:
        raw.append(0)  # Filter "None"
        for r, g, b, a in row:
            raw += bytes((r, g, b, a))

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)  # 8 Bit, RGBA
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def background(color):
    rgb = tuple(round(BG_BASE[i] + (color[i] - BG_BASE[i]) * BG_STRENGTH) for i in range(3))
    clear = (0, 0, 0, 0)
    fill = rgb + (BG_ALPHA,)
    corners = {(BG_FIRST, BG_FIRST), (BG_LAST, BG_FIRST), (BG_FIRST, BG_LAST), (BG_LAST, BG_LAST)}
    rows = []
    for y in range(SIZE):
        row = []
        for x in range(SIZE):
            inside = BG_FIRST <= x <= BG_LAST and BG_FIRST <= y <= BG_LAST
            row.append(fill if inside and (x, y) not in corners else clear)
        rows.append(row)
    return png_bytes(SIZE, SIZE, rows)


def frame(color):
    clear = (0, 0, 0, 0)
    corners = {(FR_FIRST, FR_FIRST), (FR_LAST, FR_FIRST), (FR_FIRST, FR_LAST), (FR_LAST, FR_LAST)}
    span = FR_LAST - FR_FIRST
    rows = []
    for y in range(SIZE):
        # senkrechter Verlauf: oben volle Farbe, unten abgedunkelt
        t = min(max((y - FR_FIRST) / span, 0.0), 1.0)
        factor = 1.0 - (1.0 - FRAME_BOTTOM_FACTOR) * t
        shade = tuple(round(c * factor) for c in color) + (FRAME_ALPHA,)
        row = []
        for x in range(SIZE):
            on_line = (FR_FIRST <= x <= FR_LAST and FR_FIRST <= y <= FR_LAST
                       and (x in (FR_FIRST, FR_LAST) or y in (FR_FIRST, FR_LAST)))
            row.append(shade if on_line and (x, y) not in corners else clear)
        rows.append(row)
    return png_bytes(SIZE, SIZE, rows)


def mcmeta(border, stretch_inner=False):
    scaling = {"type": "nine_slice", "width": SIZE, "height": SIZE, "border": border}
    if stretch_inner:
        scaling["stretch_inner"] = True
    return json.dumps({"gui": {"scaling": scaling}}, indent=4)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "RankSign-Tooltips.zip"
    base = f"assets/{NAMESPACE}/textures/gui/sprites/tooltip"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("pack.mcmeta", json.dumps({
            "pack": {
                "description": "RankSign: farbige Tooltips pro Rang",
                "min_format": 88,    # Minecraft 26.2
                "max_format": 104,   # Minecraft 26.4
            }
        }, indent=4))
        for name, hex_color in COLORS.items():
            color = hex_to_rgb(hex_color)
            z.writestr(f"{base}/{name}_background.png", background(color))
            z.writestr(f"{base}/{name}_background.png.mcmeta", mcmeta(9))
            z.writestr(f"{base}/{name}_frame.png", frame(color))
            z.writestr(f"{base}/{name}_frame.png.mcmeta", mcmeta(10, stretch_inner=True))
    print(f"Pack geschrieben: {out} ({len(COLORS)} Farben)")


if __name__ == "__main__":
    main()
