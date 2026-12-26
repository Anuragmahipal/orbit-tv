#!/usr/bin/env python3
"""Prepares your photos for the TV. Needs Python 3 and Pillow. Your originals are never changed.

  photos/family/*              screen saver photos -> app/assets/family/01.jpg, 02.jpg, ...
  photos/front.* + back.*      the start-up card's two sides (optional) -> app/assets/intro/

Every photo is fitted to 4:5. To choose the part to keep, write photos/crops.json:
  {"holiday.jpg": {"box": [left, top, right, bottom], "fill": true, "turn": 90}}
box is in pixels after turning. fill shows the whole box, with a dark blurred copy of the photo above and below: use it
for wide groups. turn is 90, 180 or 270 degrees to the left. {"skip": true} leaves a photo out.
Without an entry, wide photos are filled and the rest are cropped around the middle, a little above centre.
"""
import json, sys
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter, ImageOps

HERE = Path(__file__).resolve().parent
PHOTOS, ASSETS = HERE.parent / "photos", HERE / "app/assets"
KINDS = {".jpg", ".jpeg", ".png", ".webp"}
CROPS = json.loads((PHOTOS / "crops.json").read_text()) if (PHOTOS / "crops.json").exists() else {}


def fitted(path, w, h):
    rule = CROPS.get(path.name, {})
    if rule.get("skip"): return None
    im = ImageOps.exif_transpose(Image.open(path)).convert("RGB")
    if rule.get("turn"): im = im.rotate(rule["turn"], expand=True)
    if rule.get("box"): im = im.crop(tuple(rule["box"]))
    if not rule.get("fill", "box" not in rule and im.width > im.height):
        return ImageOps.fit(im, (w, h), Image.LANCZOS, centering=(.5, .4))
    back = ImageEnhance.Brightness(ImageOps.fit(im, (w, h), Image.LANCZOS).filter(ImageFilter.GaussianBlur(48))).enhance(.45)
    front = ImageOps.contain(im, (w, h), Image.LANCZOS)
    back.paste(front, ((w - front.width) // 2, (h - front.height) // 2))
    return back


def family():
    src = sorted(p for p in (PHOTOS / "family").glob("*") if p.suffix.lower() in KINDS)
    out = ASSETS / "family"; out.mkdir(parents=True, exist_ok=True)
    for old in out.glob("[0-9][0-9].jpg"): old.unlink()
    made = []
    for p in src:
        im = fitted(p, 528, 660)
        if im: im.save(out / f"{len(made) + 1:02d}.jpg", quality=88); made.append(im)
    print(f"{len(made)} screen saver photos")
    if made and "--sheet" in sys.argv:
        s = Image.new("RGB", (4 * 276, (len(made) + 3) // 4 * 342), "white")
        for i, im in enumerate(made): s.paste(im.resize((264, 330)), (6 + i % 4 * 276, 6 + i // 4 * 342))
        s.save(PHOTOS / "sheet.png"); print("Overview: photos/sheet.png")


def intro():
    sides = {"family": next(PHOTOS.glob("front.*"), None), "me": next(PHOTOS.glob("back.*"), None)}
    if None in sides.values(): print("No start-up card (it needs photos/front.* and photos/back.*)"); return
    out = ASSETS / "intro"; out.mkdir(parents=True, exist_ok=True); w, h, r, pad, ss = 640, 800, 52, 4, 4
    for name, path in sides.items():
        card = fitted(path, w, h); src = card.copy(); big = (w * ss, h * ss); edge = (0, 0, big[0] - 1, big[1] - 1)
        mask, rim = Image.new("L", big), Image.new("L", big)
        ImageDraw.Draw(mask).rounded_rectangle(edge, r * ss, fill=255); ImageDraw.Draw(rim).rounded_rectangle(edge, r * ss, outline=70, width=2 * ss)
        card.paste((255, 255, 255), (0, 0), rim.resize((w, h), Image.LANCZOS)); card.putalpha(mask.resize((w, h), Image.LANCZOS))
        full = Image.new("RGBA", (w + 2 * pad, h + 2 * pad)); full.paste(card, (pad, pad)); full.save(out / f"{name}.webp", quality=90, method=6)
        g = ImageOps.fit(src, (640, 360), Image.LANCZOS).filter(ImageFilter.GaussianBlur(60)); g = ImageEnhance.Brightness(ImageEnhance.Color(g).enhance(1.35)).enhance(.8)
        fall = ImageOps.invert(Image.radial_gradient("L")).resize((640, 360), Image.BICUBIC); g = ImageChops.multiply(g, Image.merge("RGB", (fall,) * 3))
        n = Image.effect_noise((640, 360), 5); ImageChops.add(g, Image.merge("RGB", (n,) * 3), 1, -128).save(out / f"{name}-glow.jpg", quality=93)
    print("Start-up card made")


family(); intro()
