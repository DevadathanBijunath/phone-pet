#!/usr/bin/env python3
"""Draws the pet, a small lop bunny with one caramel ear, in five states.

Run: python3 art/build.py

It writes art/svg/*.svg and the Android versions in app/src/main/res/drawable/pet_*.xml.
Do not edit those files by hand. Only paths, ellipses, strokes and gradients are used, so both
formats stay identical and no image files are needed.
"""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

INK, WHITE = "#3A2A2C", "#FFFFFF"
FUR_TOP, FUR_LOW = "#FFF9EF", "#EBD0B0"
CARAMEL_TOP, CARAMEL_LOW = "#DDA468", "#BF7F47"
PINK, NOSE, BLUSH, PAW, PAW_SHADE = "#F5B9AE", "#E5857F", "#F49186", "#FFF8EC", "#D2AE88"

# ear = how far the ears have fallen, 0 to 1. This is the pet's health meter.
STATES = {
    "healthy": dict(ear=0, eyes="open", mouth="smile", blush=.55, sink=0),
    "tired": dict(ear=.44, eyes="heavy", mouth="yawn", blush=.35, sink=6),
    "sick": dict(ear=.80, eyes="worry", mouth="wobble", blush=.85, sink=10, thermometer=True),
    "very_sick": dict(ear=1, eyes="squeezed", mouth="wobble", blush=.95, sink=16, patch=True, blanket=True),
    "sleeping": dict(ear=.90, eyes="closed", mouth="small", blush=.45, sink=18, blanket=True),
}

BODY = "M256 150 C346 150 408 222 418 312 C428 398 376 442 256 442 C136 442 84 398 94 312 C104 222 166 150 256 150 Z"
EAR = "M-18 4 C-44 -44 -47 -124 -8 -150 C0 -155 8 -154 14 -148 C47 -118 43 -44 18 4 C10 16 -10 16 -18 4 Z"
EAR_INSIDE = "M-8 -22 C-24 -58 -25 -106 -3 -126 C1 -129 5 -128 8 -125 C27 -104 24 -56 8 -22 C4 -15 -4 -15 -8 -22 Z"


def path(d, fill="none", stroke=None, width=0, alpha=None):
    if stroke:
        a = f' stroke-opacity="{alpha}"' if alpha is not None else ""
        return (f'<path d="{d}" fill="none" stroke="{stroke}" stroke-width="{width}" '
                f'stroke-linecap="round" stroke-linejoin="round"{a}/>')
    a = f' fill-opacity="{alpha}"' if alpha is not None else ""
    return f'<path d="{d}" fill="{fill}"{a}/>'


def oval(cx, cy, rx, ry, fill, alpha=None):
    a = f' fill-opacity="{alpha}"' if alpha is not None else ""
    return f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{fill}"{a}/>'


def ears(fall):
    out = ""
    for side, fur in ((-1, "url(#ear)"), (1, "url(#caramel)")):
        turn = side * (12 + 134 * fall)
        out += (f'<g transform="translate({256 + side * 58} 180) rotate({turn:.1f})">'
                + path(EAR, fur) + path(EAR_INSIDE, PINK) + "</g>")
    return out


def eye(kind, side):
    x, y = 256 + side * 70, 312
    if kind == "closed":
        return path(f"M{x-23} {y+4} C{x-13} {y+19} {x+13} {y+19} {x+23} {y+4}", stroke=INK, width=8)
    if kind == "squeezed":
        inner, outer = x - side * 17, x + side * 18
        return path(f"M{outer} {y-12} L{inner} {y+3} L{outer} {y+17}", stroke=INK, width=8)
    out = (oval(x, y, 27, 32, INK) + oval(x, y + 16, 15, 10, "#8A5A50", .55)
           + (oval(x - 7, y + 6, 6.5, 6.5, WHITE) if kind == "heavy" else oval(x - 8, y - 11, 10.5, 10.5, WHITE)) + oval(x + 10, y + 11, 4.5, 4.5, WHITE, .85))
    if kind == "heavy":
        # Sleepy, not cross: the lid falls towards the outside of the face.
        out += (f'<g transform="rotate({side * 13} {x} {y})">'
                + path(f"M{x-37} {y-1} C{x-36} {y-48} {x+36} {y-48} {x+37} {y-1} C{x+16} {y-8} {x-16} {y-8} {x-37} {y-1} Z", "url(#lid)")
                + path(f"M{x-29} {y-3} C{x-13} {y-8} {x+13} {y-8} {x+29} {y-3}", stroke=INK, width=7) + "</g>")
    if kind == "worry":
        out += path(f"M{x-side*18} {y-56} C{x-side*8} {y-56} {x+side*8} {y-51} {x+side*18} {y-42}", stroke=INK, width=7)
    return out


def mouth(kind):
    if kind == "smile":
        return (path("M245 351 C246 373 266 373 267 351 Z", "#E8756F")
                + path("M232 346 C234 359 252 359 256 346 C260 359 278 359 280 346", stroke=INK, width=6.5))
    if kind == "yawn":
        return oval(256, 358, 9, 11, INK) + oval(256, 363, 5.5, 5, "#E8756F")
    if kind == "small":
        return path("M244 350 C250 356 262 356 268 350", stroke=INK, width=6.5)
    return path("M238 356 C243 347 249 347 254 353 C259 359 266 359 273 350", stroke=INK, width=6.5)


def gradient(kind, name, where, top, low):
    return (f'<{kind} id="{name}" gradientUnits="userSpaceOnUse" {where}>'
            f'<stop offset="0" stop-color="{top}"/><stop offset="1" stop-color="{low}"/></{kind}>')


def draw(s):
    upright = 'x1="0" y1="-150" x2="0" y2="10"'
    o = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">', "<defs>",
         gradient("radialGradient", "fur", 'cx="220" cy="216" r="262"', FUR_TOP, FUR_LOW),
         gradient("linearGradient", "ear", upright, FUR_TOP, "#F1DCC2"),
         gradient("linearGradient", "caramel", upright, CARAMEL_LOW, CARAMEL_TOP),
         gradient("linearGradient", "lid", 'x1="0" y1="262" x2="0" y2="312"', "#FCF1E2", "#F3DFC6"),
         gradient("linearGradient", "blanket", 'x1="0" y1="376" x2="0" y2="462"', "#7FA6B8", "#5A8298"),
         "</defs>",
         oval(256, 458, 150, 14, "#1E2A30", .12),
         f'<g transform="translate(0 {s["sink"]})">']
    ears_in_front = s["ear"] > .5
    if not ears_in_front: o.append(ears(s["ear"]))
    o += [path(BODY, "url(#fur)"),
          path("M238 158 C238 138 250 130 254 144 C258 126 276 128 274 158 Z", FUR_TOP)]
    if ears_in_front: o.append(ears(s["ear"]))
    for side in (-1, 1):
        o += [oval(256 + side * 114, 352, 27, 17, BLUSH, s["blush"]), eye(s["eyes"], side)]
    o += [path("M247 329 C247 322 265 322 265 329 C265 335 260 339 256 339 C252 339 247 335 247 329 Z", NOSE),
          mouth(s["mouth"])]
    if s.get("patch"):
        o.append('<g transform="translate(256 232) rotate(-5)">'
                 + path("M-46 -24 C-46 -32 -42 -34 -36 -34 L36 -34 C42 -34 46 -32 46 -24 L46 14 C46 22 42 24 36 24 L-36 24 C-42 24 -46 22 -46 14 Z", "#BFE0E8")
                 + path("M-30 -20 L30 -20", stroke=WHITE, width=7, alpha=.8) + "</g>")
    if s.get("thermometer"):
        o.append('<g transform="translate(270 356) rotate(24)">'
                 + path("M0 0 L66 0", stroke="#B9CCD3", width=18) + path("M1 0 L65 0", stroke=WHITE, width=12)
                 + path("M26 0 L62 0", stroke="#E2645C", width=6) + "</g>")
    if s.get("blanket"):
        o += [path("M84 388 C120 366 176 380 256 380 C336 380 392 366 428 388 C448 416 444 440 418 446 C330 456 182 456 94 446 C68 440 64 416 84 388 Z", "url(#blanket)"),
              path("M88 397 C124 379 180 392 256 392 C332 392 388 379 424 397", stroke="#E4EFF2", width=11)]
        for x, y in ((128, 424), (192, 430), (256, 422), (320, 430), (384, 424)):
            o.append(oval(x, y, 5, 5, "#E4EFF2", .6))
        o += [oval(256 + side * 44, 386, 24, 17, PAW) for side in (-1, 1)]
    else:
        for side in (-1, 1):
            o += [oval(256 + side * 40, 395, 21, 17, PAW_SHADE, .5), oval(256 + side * 40, 391, 21, 16, PAW),
                  oval(256 + side * 72, 440, 42, 20, PAW_SHADE, .45), oval(256 + side * 72, 437, 42, 20, PAW)]
    o.append("</g></svg>")
    return "\n".join(o) + "\n"


# SVG to Android vector drawable, for exactly the shapes used above.

def argb(colour, alpha=1.0):
    return f"#{round(float(alpha) * 255):02X}{colour[1:]}"


def to_drawable(svg):
    root = ET.fromstring(re.sub(r' xmlns="[^"]+"', "", svg))
    fills = {}
    for g in root.find("defs"):
        stops = [argb(s.get("stop-color"), s.get("stop-opacity", 1)) for s in g]
        if g.tag == "linearGradient":
            where = " ".join(f'android:{a}="{g.get(b)}"' for a, b in (("startX", "x1"), ("startY", "y1"), ("endX", "x2"), ("endY", "y2")))
            kind = "linear"
        else:
            where = f'android:centerX="{g.get("cx")}" android:centerY="{g.get("cy")}" android:gradientRadius="{g.get("r")}"'
            kind = "radial"
        fills[f"url(#{g.get('id')})"] = f'<gradient android:type="{kind}" {where} android:startColor="{stops[0]}" android:endColor="{stops[1]}"/>'

    def shape(e):
        if e.tag == "ellipse":
            cx, cy, rx, ry = (float(e.get(k)) for k in ("cx", "cy", "rx", "ry"))
            d = f"M{cx - rx:g},{cy:g}a{rx:g},{ry:g} 0,1 1,{2 * rx:g} 0a{rx:g},{ry:g} 0,1 1,{-2 * rx:g} 0Z"
        else:
            d = e.get("d")
        fill = e.get("fill")
        if e.get("stroke"):
            return (f'<path android:pathData="{d}" android:strokeColor="{argb(e.get("stroke"), e.get("stroke-opacity", 1))}" '
                    f'android:strokeWidth="{e.get("stroke-width")}" android:strokeLineCap="round" android:strokeLineJoin="round"/>')
        if fill in fills:
            return (f'<path android:pathData="{d}"><aapt:attr name="android:fillColor">{fills[fill]}</aapt:attr></path>')
        return f'<path android:pathData="{d}" android:fillColor="{argb(fill, e.get("fill-opacity", 1))}"/>'

    def group(e):
        t = e.get("transform")
        attrs = ""
        if m := re.search(r"translate\((\S+) (\S+)\)", t):
            attrs += f' android:translateX="{m[1]}" android:translateY="{m[2]}"'
        if m := re.search(r"rotate\((\S+?)(?: (\S+) (\S+))?\)", t):
            attrs += f' android:rotation="{m[1]}"'
            if m[2]: attrs += f' android:pivotX="{m[2]}" android:pivotY="{m[3]}"'
        return f"<group{attrs}>\n{children(e)}\n</group>"

    def children(e):
        return "\n".join(group(c) if c.tag == "g" else shape(c) for c in e if c.tag != "defs")

    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by art/build.py. Do not edit by hand. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"\n'
            '    android:width="200dp" android:height="200dp" android:viewportWidth="512" android:viewportHeight="512">\n'
            f"{children(root)}\n</vector>\n")


def icon_shape():
    """One-colour version for themed icons and small places."""
    holes = "".join(f"M{x - 25} 312a25 30 0 1 1 50 0a25 30 0 1 1 -50 0Z" for x in (186, 326))
    ear = lambda side: (f'<group android:translateX="{256 + side * 58}" android:translateY="180" android:rotation="{side * 12}">'
                        f'<path android:pathData="{EAR}" android:fillColor="#FF000000"/></group>')
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by art/build.py. Do not edit by hand. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp" android:viewportWidth="512" android:viewportHeight="512">\n'
            f'{ear(-1)}\n{ear(1)}\n<path android:pathData="{BODY} {holes}" android:fillType="evenOdd" android:fillColor="#FF000000"/>\n</vector>\n')


if __name__ == "__main__":
    here = Path(__file__).parent
    svgs, drawables = here / "svg", here.parent / "app/src/main/res/drawable"
    svgs.mkdir(exist_ok=True)
    drawables.mkdir(parents=True, exist_ok=True)
    for name, state in STATES.items():
        svg = draw(state)
        (svgs / f"{name.replace('_', '-')}.svg").write_text(svg)
        (drawables / f"pet_{name}.xml").write_text(to_drawable(svg))
    (drawables / "pet_shape.xml").write_text(icon_shape())
