#!/usr/bin/env python3
"""Make Valkryie Native's launcher icons from the logo (docs/branding/valkryie-logo.png, transparent background).

Usage: python3 scripts/make_launcher_icons.py [logo.png]   (needs Pillow)

Writes into peanuts-native/android/app/src/peanuts/res/:
- drawable-nodpi/ic_valkryie_launcher_foreground.png: the adaptive icon's foreground, 432 px (108 dp at xxxhdpi), with the
  logo's longest side at 56 % (inside the 66 dp safe zone; the background colour is ic_launcher_background in
  values/mali_branding.xml);
- drawable-nodpi/ic_valkryie_launcher_mono.png: the same shape in white, for the themed (monochrome) icon;
- mipmap-*/ic_launcher.png and ic_launcher_round.png: legacy square and round icons on white;
- drawable-nodpi/ic_valkryie_inapp.png: the badge in the app's header and About page (256 px, logo at 80 %; Ui.badge and PUi.badge draw
  it on white with rounded corners).
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'peanuts-native/android/app/src/peanuts/res'
src = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'docs/branding/valkryie-logo.png'

logo = Image.open(src).convert('RGBA')
logo = logo.crop(logo.getchannel('A').point(lambda v: 255 if v > 5 else 0).getbbox())   # the logo's own extent


def canvas(size, frac, bg=None, mono=False):
    """The logo centred on a size x size canvas, its longest side frac of it"""
    c = Image.new('RGBA', (size, size), bg or (0, 0, 0, 0))
    w, h = logo.size
    sc = frac * size / max(w, h)
    piece = logo.resize((max(1, round(w * sc)), max(1, round(h * sc))), Image.LANCZOS)
    if mono:
        white = Image.new('RGBA', piece.size, (255, 255, 255, 255))
        white.putalpha(piece.getchannel('A'))
        piece = white
    c.alpha_composite(piece, ((size - piece.size[0]) // 2, (size - piece.size[1]) // 2))
    return c


canvas(432, 0.56).save(RES / 'drawable-nodpi/ic_valkryie_launcher_foreground.png', optimize=True)
canvas(432, 0.56, mono=True).save(RES / 'drawable-nodpi/ic_valkryie_launcher_mono.png', optimize=True)
for dpi, px in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
    big = px * 4   # drawn at 4x, then scaled down
    canvas(big, 0.72, bg=(255, 255, 255, 255)).resize((px, px), Image.LANCZOS).save(RES / f'mipmap-{dpi}/ic_launcher.png', optimize=True)
    mask = Image.new('L', (big, big), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, big - 1, big - 1), fill=255)
    rnd = canvas(big, 0.62, bg=(255, 255, 255, 255))
    rnd.putalpha(mask)
    rnd.resize((px, px), Image.LANCZOS).save(RES / f'mipmap-{dpi}/ic_launcher_round.png', optimize=True)
canvas(256, 0.80).save(RES / 'drawable-nodpi/ic_valkryie_inapp.png', optimize=True)
print('icons written under', RES)
