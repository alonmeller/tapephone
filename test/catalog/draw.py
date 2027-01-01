#!/usr/bin/env python3
"""Draws made-up covers for the sample catalogue, so the tests need nobody else's pictures."""
import json, math, os, random
from PIL import Image, ImageChops, ImageDraw, ImageFont, features
HERE = os.path.dirname(os.path.abspath(__file__)); F = HERE + "/../../app/assets/fonts/"; N = 1200
def grad(a, b, s=N): g = Image.new("L", (1, s)); g.putdata([int(255 * i / (s - 1)) for i in range(s)]); g = g.resize((s, s)); return Image.composite(Image.new("RGB", (s, s), b), Image.new("RGB", (s, s), a), g)
def font(n, z): return ImageFont.truetype(F + n + ".ttf", z)
def words(im, s, xy, f, col, an="la"):
    t = s[::-1] if not features.check("raqm") and any("א" <= c <= "ת" for c in s) else s; ImageDraw.Draw(im).text(xy, t, font=f, fill=col, anchor=an)
def sea(r, c): im = grad(c[0], c[1]); d = ImageDraw.Draw(im); d.ellipse((330, 260, 870, 800), fill=c[2]); [d.rectangle((0, 560 + i * 44, N, 560 + i * 44 + 10 + i * 3), fill=c[1]) for i in range(9)]; d.rectangle((0, 900, N, N), fill=c[3]); return im
def rings(r, c): im = Image.new("RGB", (N, N), c[0]); d = ImageDraw.Draw(im); [d.ellipse((600 - q, 740 - q, 600 + q, 740 + q), fill=c[1 + i % 3]) for i, q in enumerate(range(440, 40, -64))]; return im
def hills(r, c):
    im = grad(c[0], c[1]); d = ImageDraw.Draw(im); d.ellipse((760, 170, 960, 370), fill=c[2])
    for k in range(4): y = 620 + k * 130; p = [(0, N)] + [(x, y + 90 * math.sin(x / (170 + 40 * k) + k * 2 + r.random()) + 40 * math.sin(x / 61 + k)) for x in range(0, N + 20, 20)] + [(N, N)]; m = k / 3; d.polygon(p, fill=tuple(int(c[1][i] * (1 - m) * .8 + c[3][i] * m) for i in range(3)))
    return im
def blocks(r, c): im = Image.new("RGB", (N, N), c[0]); d = ImageDraw.Draw(im); d.rectangle((90, 330, 560, 1110), fill=c[1]); d.pieslice((330, 330, 1110, 1110), 180, 360, fill=c[2]); d.ellipse((640, 760, 1060, 1180), fill=c[3]); d.rectangle((560, 720, 1110, 760), fill=c[1]); return im
def town(r, c):
    im = grad(c[0], c[1]); d = ImageDraw.Draw(im); [d.ellipse((x, y, x + 5, y + 5), fill=(255, 255, 240)) for x, y in [(r.randrange(N), r.randrange(560)) for _ in range(90)]]; x = -20
    while x < N:
        w = r.randrange(90, 190); h = r.randrange(260, 640); d.rectangle((x, N - h, x + w, N), fill=c[3]); [d.rectangle((a, b, a + 16, b + 24), fill=c[2]) for a in range(x + 18, x + w - 20, 36) for b in range(N - h + 26, N, 48) if r.random() < .34]; x += w + 6
    return im
def road(r, c): im = grad(c[0], c[1]); d = ImageDraw.Draw(im); d.rectangle((0, 640, N, N), fill=c[3]); d.polygon([(560, 640), (640, 640), (1120, N), (80, N)], fill=(38, 36, 40)); [d.polygon([(600 - q * 2, y), (600 + q * 2, y), (600 + q * 3, y + q * 12), (600 - q * 3, y + q * 12)], fill=c[2]) for q, y in ((1, 665), (2, 705), (4, 775), (7, 900), (11, 1090))]; d.ellipse((470, 380, 730, 640), fill=c[2]); d.rectangle((0, 641, N, 648), fill=c[3]); d.polygon([(560, 640), (640, 640), (660, 660), (540, 660)], fill=(38, 36, 40)); return im
def leaves(r, c):
    im = Image.new("RGB", (N, N), c[0])
    for i in range(9): z = r.randrange(260, 480); l = Image.new("L", (z, z)); d = ImageDraw.Draw(l); [d.ellipse((z * .5 - z * .09, z * .04, z * .5 + z * .09, z * .56), fill=255)]; l2 = Image.new("L", (z, z)); [l2.paste(255, (0, 0), l.rotate(a, center=(z / 2, z / 2), resample=Image.BICUBIC)) for a in range(0, 360, 45 if i % 2 else 60)]; im.paste(c[1 + i % 3], (r.randrange(-60, N - 240), 300 + r.randrange(-40, N - 560)), l2)
    return im
def rain(r, c): im = grad(c[0], c[1]); d = ImageDraw.Draw(im); [d.line((x, y, x - 46, y + 150), fill=c[2] if r.random() < .5 else c[3], width=r.choice((4, 7, 10))) for x, y in [(r.randrange(N + 90), r.randrange(300, N)) for _ in range(190)]]; return im
def boat(r, c): im = grad(c[0], c[1]); d = ImageDraw.Draw(im); d.polygon([(600, 330), (600, 800), (880, 800)], fill=(250, 246, 236)); d.polygon([(575, 430), (575, 800), (390, 800)], fill=c[2]); d.polygon([(340, 825), (910, 825), (800, 950), (430, 950)], fill=c[3]); [d.line([(x, 940 + k * 62 + 20 * math.sin(x / 50 + k * 1.3)) for x in range(0, N + 10, 10)], fill=(250, 246, 236), width=9) for k in range(4)]; return im
P = [((246, 178, 74), (214, 76, 56), (255, 226, 160), (72, 32, 58)), ((28, 62, 92), (220, 122, 62), (244, 214, 160), (62, 34, 48)), ((238, 229, 208), (206, 72, 42), (34, 84, 92), (232, 168, 58)), ((16, 22, 48), (70, 44, 98), (250, 206, 112), (10, 12, 26)), ((116, 176, 172), (238, 226, 196), (222, 88, 60), (34, 70, 74)), ((62, 30, 44), (196, 74, 88), (250, 196, 150), (30, 18, 30)), ((228, 220, 198), (40, 96, 72), (226, 140, 50), (184, 52, 44)), ((20, 74, 84), (10, 30, 46), (132, 212, 200), (244, 236, 214))]
A = [sea, rings, hills, blocks, town, road, leaves, rain, boat]
def make(i, artist, title):
    r = random.Random(i * 7 + 3); im = A[i % len(A)](r, P[(i * 3 + i // len(A)) % len(P)]); dark = sum(im.resize((8, 8)).crop((0, 0, 8, 2)).resize((1, 1)).getpixel((0, 0))) < 400; col = (250, 244, 228) if dark else (30, 24, 22); he = any("א" <= c <= "ת" for c in title); f = font(("print_a", "print_b", "print_c", "print_d")[i % 4], 170)
    while f.getlength(title) > N - 150: f = ImageFont.truetype(f.path, int(f.size * .93))
    x, an = (N - 72, "ra") if he else (72, "la"); words(im, title, (x, 60), f, col, an); g = font("uib", 58); words(im, artist, (x, 76 + f.size * 1.02), g, col, an); im = im.resize((600, 600), Image.LANCZOS); z = Image.effect_noise((600, 600), 15).convert("RGB"); return ImageChops.overlay(im, Image.blend(Image.new("RGB", (600, 600), (128, 128, 128)), z, .5))
if __name__ == "__main__":
    os.makedirs(HERE + "/covers", exist_ok=True); n = 0
    for a in json.load(open(HERE + "/sample.json", encoding="utf-8")):
        for x in a["albums"]:
            if x.get("cover", True): make(n, a["name"], x["print"] if "print" in x else x["title"]).save(f"{HERE}/covers/{x['id']}.jpg", quality=84)
            n += 1
    print(n, "covers")
