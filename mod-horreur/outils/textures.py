"""Génère toutes les textures du mod. Usage : python3 outils/textures.py (nécessite Pillow)."""
import math, random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

A = Path(__file__).resolve().parent.parent / "src/main/resources/assets/guetteur"
T = A / "textures"
random.seed(13)

def peau():
    im = Image.new("RGBA", (64, 64))
    for y in range(64):
        for x in range(64):
            v = random.randint(9, 20)
            im.putpixel((x, y), (v, v, v + 2, 255))
    # Visage livide : face avant de la tête (8,8)-(15,16)
    for y in range(8, 17):
        for x in range(8, 16):
            v = random.randint(168, 200) - (22 if x in (8, 15) or y in (8, 16) else 0)
            im.putpixel((x, y), (v, v - 4, v - 14, 255))
    # Côtes sur le torse (4,22)-(11,35)
    for y in (24, 26, 28, 30):
        for x in (5, 6, 9, 10):
            im.putpixel((x, y), (46, 42, 42, 255))
    # Mains ensanglantées
    for y in range(41, 46):
        for x in range(32, 40):
            im.putpixel((x, y), (random.randint(60, 100), 8, 8, 255))
    return im

def orbites(im):
    for x in (9, 10, 13, 14):
        for y in (10, 11, 12):
            im.putpixel((x, y), (4, 4, 5, 255))
    for x, y in ((9, 13), (14, 13), (14, 14)):
        im.putpixel((x, y), (40, 10, 10, 255))

calme = peau(); orbites(calme)
chasse = calme.copy()
for x in range(10, 14):
    calme.putpixel((x, 15), (30, 12, 12, 255))
for y in (13, 14, 15, 16):
    for x in range(10, 14):
        chasse.putpixel((x, y), (28, 0, 0, 255))
for x in (10, 12):
    chasse.putpixel((x, 13), (225, 215, 190, 255)); chasse.putpixel((x + 1, 16), (225, 215, 190, 255))
calme.save(T / "entity/guetteur.png"); chasse.save(T / "entity/guetteur_chasse.png")
yeux = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
for x in (10, 13):
    yeux.putpixel((x, 11), (255, 255, 255, 255))
yeux.save(T / "entity/guetteur_yeux.png")

# Vignette : bords noirs, centre transparent, soupçon de rouge
v = Image.new("RGBA", (256, 256))
for y in range(256):
    for x in range(256):
        d = math.hypot((x - 127.5) / 127.5, (y - 127.5) / 127.5)
        a = max(0, min(1, (d - 0.45) / 0.75))
        v.putpixel((x, y), (int(26 * (1 - a)), 0, 0, int(245 * a ** 1.3)))
v.save(T / "gui/vignette.png")

# Visage du jumpscare, dessiné en 512 puis réduit
def flou(forme, r):
    m = Image.new("L", (512, 512)); forme(ImageDraw.Draw(m)); return m.filter(ImageFilter.GaussianBlur(r))
im = Image.new("RGB", (512, 512), (0, 0, 0))
im.paste((176, 170, 154), mask=flou(lambda d: d.polygon([(256, 14), (370, 50), (412, 170), (392, 310), (335, 470), (256, 506), (177, 470), (120, 310), (100, 170), (142, 50)], fill=255), 16))
im.paste((70, 62, 58), mask=flou(lambda d: (d.ellipse((112, 260, 190, 420), fill=190), d.ellipse((322, 260, 400, 420), fill=190), d.ellipse((130, 95, 250, 265), fill=200), d.ellipse((262, 95, 382, 265), fill=200)), 18))
noir = lambda d: (d.ellipse((142, 118, 240, 246), fill=255), d.ellipse((272, 112, 370, 246), fill=255),
                  d.polygon([(246, 262), (234, 296), (252, 290)], fill=255), d.polygon([(266, 262), (278, 296), (260, 290)], fill=255),
                  d.polygon([(166, 318), (256, 300), (346, 318), (338, 420), (256, 488), (174, 420)], fill=255))
im.paste((3, 0, 0), mask=flou(noir, 5))
d = ImageDraw.Draw(im)
for i in range(11):  # dents irrégulières
    x = 176 + i * 15
    haut = 318 - (1 - abs(i - 5) / 5) * 13
    d.polygon([(x, haut), (x + 12, haut), (x + 6 + random.randint(-3, 3), haut + random.randint(26, 58))], fill=(196, 182, 140))
    if 1 <= i <= 9:
        bas = 420 + (1 - abs(i - 5) / 5) * 60
        d.polygon([(x, bas), (x + 12, bas), (x + 6, bas - random.randint(24, 48))], fill=(176, 160, 120))
for ox in (155, 190, 222, 290, 326, 356):  # coulures sous les yeux
    x, y = ox, random.randint(222, 238)
    for _ in range(random.randint(50, 120)):
        x += random.choice((-1, 0, 0, 1)); y += 1
        d.line((x - 2, y, x + 2, y), fill=(52, 4, 4))
for _ in range(38):  # craquelures
    x, y = random.randint(130, 380), random.randint(30, 470)
    for _ in range(random.randint(8, 26)):
        nx, ny = x + random.randint(-5, 5), y + random.randint(-1, 7)
        d.line((x, y, nx, ny), fill=(58, 50, 48)); x, y = nx, ny
im = im.filter(ImageFilter.GaussianBlur(1.1))
for cx, cy in ((196, 186), (316, 182)):  # pupilles
    im.paste((255, 250, 235), mask=flou(lambda d: d.ellipse((cx - 9, cy - 9, cx + 9, cy + 9), fill=255), 3))
im = im.resize((256, 256), Image.LANCZOS)
px = im.load()
for y in range(256):
    for x in range(256):
        n = random.randint(-14, 14); r, g, b = px[x, y]
        if r + g + b > 24:
            px[x, y] = (max(0, min(255, r + n)), max(0, min(255, g + n)), max(0, min(255, b + n)))
im.convert("RGBA").save(T / "gui/jumpscare.png")
im.resize((128, 128), Image.LANCZOS).save(A / "icon.png")

def pixels(lignes, palette, nom):
    im = Image.new("RGBA", (16, 16))
    for y, l in enumerate(lignes):
        assert len(l) == 16, (nom, y)
        for x, c in enumerate(l):
            if c != ".":
                im.putpixel((x, y), palette[c] + (255,))
    im.save(T / f"item/{nom}.png")

pixels(["................", ".........kk.....", "........kvk.....", ".......kvvk.....", "......kvwvk.....", "......kvwvk.....",
        ".....kpvwvk.....", ".....kpvvpk.....", "....kppvvpk.....", "....kpdvpk......", "....kpdvpk......", ".....kddk.......",
        ".....kdk........", "......k.........", "................", "................"],
       {"k": (8, 6, 12), "v": (62, 48, 84), "w": (150, 130, 185), "p": (38, 28, 54), "d": (22, 16, 32)}, "eclat_ombre")
pixels(["....bb....bb....", "...b........b...", "...b........b...", "....b......b....", ".....b....b.....", "......bggb......",
        ".....gyyyyg.....", "....gyooooyg....", "...gyowwwwoyg...", "...gowwaawwog...", "...gowwaawwog...", "...gyowwwwoyg...",
        "....gyooooyg....", ".....gyyyyg.....", "......gggg......", "................"],
       {"b": (84, 60, 40), "g": (140, 92, 20), "y": (246, 204, 70), "o": (190, 134, 34), "w": (214, 190, 245), "a": (88, 40, 140)}, "talisman")
