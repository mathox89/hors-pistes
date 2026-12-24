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

# ---- Créatures de Noël ----
# Chaque boîte du modèle est dépliée comme dans Minecraft : (u, v, largeur, hauteur, profondeur).

def bruite(c, n):
    k = random.randint(-n, n)
    return tuple(max(0, min(255, v + k)) for v in c) + (255,)

def remplir(im, x, y, w, h, couleur, n=9):
    for i in range(w):
        for j in range(h):
            im.putpixel((x + i, y + j), bruite(couleur, n))

def faces(b):
    u, v, w, h, p = b
    return {"dessus": (u + p, v, w, p), "dessous": (u + p + w, v, w, p), "droite": (u, v + p, p, h),
            "avant": (u + p, v + p, w, h), "gauche": (u + p + w, v + p, p, h), "arriere": (u + 2 * p + w, v + p, w, h)}

def boite(im, b, couleur, n=9):
    for f in faces(b).values():
        remplir(im, *f, couleur, n)

def tacher(im, b, nombre, couleur=(70, 4, 6)):
    """Éclaboussures de sang, réparties sur les faces visibles."""
    fs = [f for k, f in faces(b).items() if k != "dessus"]
    for _ in range(nombre):
        x, y, w, h = random.choice(fs)
        i, j = random.randrange(w), random.randrange(h)
        for k in range(random.randint(1, 4)):
            if j + k < h:
                im.putpixel((x + i, y + j + k), bruite(couleur, 10))

def points(im, x, y, lignes, palette):
    for j, l in enumerate(lignes):
        for i, c in enumerate(l):
            if c in palette:
                im.putpixel((x + i, y + j), bruite(palette[c], 5))

ROUGE, BLANC, PEAU, NOIR = (150, 18, 24), (222, 218, 210), (196, 150, 128), (18, 14, 14)

def pere_noel(en_chasse):
    im = Image.new("RGBA", (128, 128))
    tete, machoire, barbe = (0, 0, 10, 10, 10), (40, 0, 8, 4, 8), (72, 0, 10, 11, 2)
    boite(im, tete, PEAU)
    boite(im, machoire, (150, 92, 84)); boite(im, barbe, BLANC, 14)
    x, y, w, h = faces(tete)["avant"]
    points(im, x, y, ["..........", "WWW....WWW", "NNNW..WNNN", ".NON..NON.", ".NNN..NNN.", "...PPPP...", "WWWPPPPWWW", "WWNNNNNNWW", "WDNDNDNDNW", "WDNDNDNDNW"],
           {"W": BLANC, "N": NOIR, "O": (255, 250, 230), "P": (178, 96, 86), "D": (226, 214, 176)})
    for f in ("droite", "gauche", "arriere"):
        fx, fy, fw, fh = faces(tete)[f]
        remplir(im, fx, fy + 5, fw, 5, BLANC, 14)
    remplir(im, *faces(tete)["dessous"], (52, 6, 8), 6)
    remplir(im, *faces(machoire)["dessus"], (70, 8, 10), 6)
    x, y, w, h = faces(machoire)["dessus"]
    for i in range(w):  # rangée de dents sur le pourtour de la mâchoire
        if i % 2 == 0:
            im.putpixel((x + i, y + h - 1), bruite((226, 214, 176), 6)); im.putpixel((x + i, y), bruite((226, 214, 176), 6))
    for nom in ("avant", "droite", "gauche"):
        fx, fy, fw, fh = faces(machoire)[nom]
        for i in range(0, fw, 2):
            im.putpixel((fx + i, fy), bruite((226, 214, 176), 6))
    # Barbe effilochée et trempée de sang en bas
    for nom in ("avant", "arriere"):
        fx, fy, fw, fh = faces(barbe)[nom]
        for i in range(fw):
            for j in range(fh):
                if j > 7 + random.randint(-1, 3) - abs(i - 4.5) * 0.4:
                    im.putpixel((fx + i, fy + j), (0, 0, 0, 0))
                elif random.random() < (0.12 + j * 0.06 + (0.15 if en_chasse else 0)):
                    im.putpixel((fx + i, fy + j), bruite((124, 12, 16), 16))
    for nom in ("droite", "gauche", "dessous"):
        remplir(im, *faces(barbe)[nom], BLANC); 
    for nom in ("droite", "gauche"):
        fx, fy, fw, fh = faces(barbe)[nom]
        for i in range(fw):
            for j in range(5, fh):
                im.putpixel((fx + i, fy + j), (0, 0, 0, 0))
    fx, fy, fw, fh = faces(barbe)["dessous"]
    for i in range(fw):
        for j in range(fh):
            im.putpixel((fx + i, fy + j), (0, 0, 0, 0))
    boite(im, (0, 20, 11, 3, 11), BLANC, 12); boite(im, (44, 20, 8, 5, 8), ROUGE); boite(im, (76, 20, 3, 3, 3), BLANC, 12)
    corps, bras, jambe, sac = (0, 36, 14, 18, 10), (48, 36, 5, 24, 5), (68, 36, 6, 16, 6), (0, 66, 14, 16, 10)
    boite(im, corps, ROUGE); boite(im, bras, ROUGE); boite(im, jambe, ROUGE); boite(im, sac, (112, 26, 26), 14)
    for nom, (fx, fy, fw, fh) in faces(corps).items():
        if nom in ("dessus", "dessous"):
            continue
        remplir(im, fx, fy + 11, fw, 2, NOIR, 4)      # ceinture
        remplir(im, fx, fy + 16, fw, 2, BLANC, 12)    # ourlet de fourrure
        if nom == "avant":
            remplir(im, fx + 6, fy, 2, 11, BLANC, 12)
            remplir(im, fx + 5, fy + 10, 4, 4, (214, 168, 48), 10)
            remplir(im, fx + 6, fy + 11, 2, 2, NOIR, 2)
    for nom, (fx, fy, fw, fh) in faces(bras).items():
        if nom in ("dessus", "dessous"):
            continue
        remplir(im, fx, fy + 15, fw, 2, BLANC, 12)
        remplir(im, fx, fy + 17, fw, 7, (150, 104, 88), 10)
        for i in range(0, fw, 2):                      # griffes
            remplir(im, fx + i, fy + 21, 1, 3, (30, 22, 20), 4)
    remplir(im, *faces(bras)["dessous"], (30, 22, 20), 4)
    for nom, (fx, fy, fw, fh) in faces(jambe).items():
        if nom not in ("dessus", "dessous"):
            remplir(im, fx, fy + 9, fw, 1, BLANC, 12); remplir(im, fx, fy + 10, fw, 6, NOIR, 5)
    remplir(im, *faces(jambe)["dessous"], NOIR, 5)
    for b, n in ((corps, 34), (bras, 26), (jambe, 10), (tete, 6), (sac, 14)):
        tacher(im, b, n)
    return im

def krampus(en_chasse):
    im = Image.new("RGBA", (128, 128))
    POIL, OS = (38, 30, 28), (208, 192, 158)
    tete = (0, 0, 8, 8, 8)
    boite(im, tete, POIL, 8)
    x, y, w, h = faces(tete)["avant"]
    points(im, x, y, ["........", "........", ".N....N.", "NRN..NRN", "NNN..NNN", ".G....G.", "..GGGG..", ".G....G."],
           {"N": (8, 4, 4), "R": (255, 60, 30), "G": (66, 52, 46)})
    museau, machoire, langue = (32, 0, 5, 4, 5), (52, 0, 5, 2, 6), (74, 0, 2, 1, 7)
    boite(im, museau, (64, 50, 46), 8); boite(im, machoire, (54, 40, 38), 8); boite(im, langue, (170, 30, 44), 12)
    x, y, w, h = faces(museau)["avant"]
    points(im, x, y, [".....", "N...N", ".....", "DNDND"], {"N": (8, 4, 4), "D": OS})
    for nom in ("droite", "gauche"):
        fx, fy, fw, fh = faces(museau)[nom]
        for i in range(0, fw, 2):
            im.putpixel((fx + i, fy + 3), bruite(OS, 8))
    remplir(im, *faces(museau)["dessous"], (60, 8, 10), 6); remplir(im, *faces(machoire)["dessus"], (60, 8, 10), 6)
    for nom in ("avant", "droite", "gauche"):
        fx, fy, fw, fh = faces(machoire)[nom]
        for i in range(0, fw, 2):
            im.putpixel((fx + i, fy), bruite(OS, 8))
    for b, c in (((0, 20, 3, 6, 3), (74, 62, 52)), ((12, 20, 2, 6, 2), (56, 46, 40)), ((20, 20, 1, 5, 1), (30, 24, 22))):
        boite(im, b, c, 10)
        for nom, (fx, fy, fw, fh) in faces(b).items():  # anneaux des cornes
            if nom not in ("dessus", "dessous"):
                for j in range(0, fh, 2):
                    remplir(im, fx, fy + j, fw, 1, tuple(v - 18 for v in c), 4)
    corps, bras, jambe, cape = (0, 36, 10, 16, 6), (32, 36, 3, 24, 3), (44, 36, 4, 20, 4), (60, 36, 14, 22, 1)
    for b in (corps, bras, jambe):
        boite(im, b, POIL, 12)
    fx, fy, fw, fh = faces(corps)["avant"]
    for j in (3, 5, 7, 9):  # côtes saillantes
        remplir(im, fx + 1, fy + j, 3, 1, (84, 70, 62), 6); remplir(im, fx + 6, fy + j, 3, 1, (84, 70, 62), 6)
    for nom, (fx, fy, fw, fh) in faces(corps).items():
        if nom not in ("dessus", "dessous"):
            for i in range(fw):  # chaîne en travers du corps
                im.putpixel((fx + i, fy + 12 + (i % 2)), bruite((120, 124, 132), 14))
    for nom, (fx, fy, fw, fh) in faces(bras).items():
        if nom not in ("dessus", "dessous"):
            remplir(im, fx, fy + 16, fw, 1, (120, 124, 132), 14)
            remplir(im, fx, fy + 20, fw, 4, (150, 136, 112), 8)
    for nom, (fx, fy, fw, fh) in faces(jambe).items():
        if nom not in ("dessus", "dessous"):
            remplir(im, fx, fy + 17, fw, 3, (16, 12, 12), 3)
    boite(im, cape, (132, 14, 20), 12)
    for nom in ("avant", "arriere"):
        fx, fy, fw, fh = faces(cape)[nom]
        remplir(im, fx, fy, fw, 2, BLANC, 12)
    dechirure = [random.randint(0, 6) for _ in range(14)]
    for i in range(14):  # bas de cape déchiré, identique des deux côtés
        for nom, col in (("avant", i), ("arriere", 13 - i)):
            fx, fy, fw, fh = faces(cape)[nom]
            for j in range(fh - dechirure[i], fh):
                im.putpixel((fx + col, fy + j), (0, 0, 0, 0))
    boite(im, (0, 62, 9, 2, 9), BLANC, 12); boite(im, (36, 62, 6, 4, 6), ROUGE)
    tacher(im, corps, 12); tacher(im, bras, 12); tacher(im, museau, 6 if en_chasse else 2)
    return im

for nom, dessin, points_yeux in (("pere_noel", pere_noel, ((12, 13), (17, 13))), ("krampus", krampus, ((9, 11), (14, 11)))):
    for suffixe, chasse_ in (("", False), ("_chasse", True)):
        random.seed(nom)
        dessin(chasse_).save(T / f"entity/{nom}{suffixe}.png")
    y = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    for p in points_yeux:
        y.putpixel(p, (255, 250, 230, 255) if nom == "pere_noel" else (255, 60, 30, 255))
    y.save(T / f"entity/{nom}_yeux.png")

def finir(im, nom):
    """Grain de pellicule, puis réduction."""
    im = im.filter(ImageFilter.GaussianBlur(1.1)).resize((256, 256), Image.LANCZOS)
    px = im.load()
    for y in range(256):
        for x in range(256):
            n = random.randint(-13, 13)
            if sum(px[x, y]) > 24:
                px[x, y] = tuple(max(0, min(255, c + n)) for c in px[x, y])
    im.convert("RGBA").save(T / f"gui/{nom}.png")

def dents(d, x0, x1, y, courbe, longueur, sens, couleur, n):
    pas = (x1 - x0) / n
    for i in range(n):
        x = x0 + i * pas
        b = y + courbe * (1 - ((i - (n - 1) / 2) / (n / 2)) ** 2)
        l = longueur * random.uniform(0.6, 1.15)
        d.polygon([(x, b), (x + pas * 0.9, b), (x + pas * 0.45 + random.randint(-3, 3), b + sens * l)], fill=couleur)

def poils(d, x0, x1, y, courbe, longueur, couleurs, n):
    for _ in range(n):
        x = random.uniform(x0, x1)
        t = (x - (x0 + x1) / 2) / ((x1 - x0) / 2)
        b = y + courbe * (1 - t * t) + random.randint(-14, 14)
        l = longueur * random.uniform(0.4, 1.0) * (1 - 0.45 * t * t)
        d.line([(x, b), (x + t * 14 + random.randint(-6, 6), b + l * 0.6), (x + t * 8 + random.randint(-10, 10), b + l)], fill=random.choice(couleurs), width=random.choice((2, 3, 4)))

random.seed(24)
im = Image.new("RGB", (512, 512))
im.paste((186, 136, 114), mask=flou(lambda d: d.ellipse((106, 70, 406, 440), fill=255), 12))
im.paste((92, 44, 38), mask=flou(lambda d: (d.ellipse((130, 130, 246, 262), fill=210), d.ellipse((266, 130, 382, 262), fill=210), d.ellipse((120, 250, 180, 330), fill=130), d.ellipse((332, 250, 392, 330), fill=130)), 16))
im.paste((168, 74, 62), mask=flou(lambda d: d.ellipse((220, 216, 292, 280), fill=230), 8))
d = ImageDraw.Draw(im)
blancs = [(226, 222, 212), (204, 198, 188), (236, 234, 228), (178, 170, 160)]
sangs = blancs[:2] + [(140, 18, 20), (110, 10, 14), (164, 34, 32)]
poils(d, 100, 412, 296, 0, 170, blancs, 420)
poils(d, 130, 382, 400, 50, 110, sangs, 420)
im = im.filter(ImageFilter.GaussianBlur(0.8))
im.paste((14, 0, 2), mask=flou(lambda d: d.polygon([(150, 300), (256, 280), (362, 300), (352, 404), (256, 462), (160, 404)], fill=255), 5))
im.paste((96, 14, 22), mask=flou(lambda d: d.ellipse((206, 396, 306, 470), fill=200), 10))
d = ImageDraw.Draw(im)
dents(d, 154, 358, 302, -16, 62, 1, (208, 192, 146), 11); dents(d, 166, 346, 398, 56, 52, -1, (190, 172, 128), 10)
poils(d, 150, 362, 274, 8, 42, blancs, 150)                        # moustache
im.paste((4, 0, 0), mask=flou(lambda d: (d.ellipse((146, 150, 238, 240), fill=255), d.ellipse((274, 150, 366, 240), fill=255)), 5))
d = ImageDraw.Draw(im)
for s in (1, -1):                                                   # sourcils furieux
    for _ in range(70):
        t = random.random(); x = 256 + s * (26 + t * 104); y = 168 - t * 44 + random.randint(-9, 9)
        d.line((x, y, x + s * random.randint(8, 20), y - random.randint(4, 14)), fill=random.choice(blancs), width=3)
im.paste((160, 16, 22), mask=flou(lambda d: d.polygon([(96, 108), (150, 0), (420, 0), (416, 108)], fill=255), 4))
d = ImageDraw.Draw(im)
for _ in range(900):
    x = random.randint(78, 434); y = 106 + random.randint(-24, 24) - 14 * (1 - ((x - 256) / 178) ** 2)
    d.ellipse((x - 5, y - 5, x + 5, y + 5), fill=random.choice(blancs))
for ox in (178, 206, 300, 338, 130, 384):
    x, y = ox, random.randint(222, 240)
    for _ in range(random.randint(40, 90)):
        x += random.choice((-1, 0, 0, 1)); y += 1; d.line((x - 2, y, x + 2, y), fill=(92, 6, 10))
for cx in (196, 316):
    im.paste((255, 248, 226), mask=flou(lambda d: d.ellipse((cx - 10, 188, cx + 10, 208), fill=255), 3))
finir(im, "jumpscare_pere_noel")

im = Image.new("RGB", (512, 512))
d = ImageDraw.Draw(im)
for s in (1, -1):                                                   # cornes annelées
    for i in range(110):
        t = i / 109; x = 256 + s * (70 + 150 * math.sin(t * 2.0)); y = 150 - 165 * t + 26 * math.sin(t * 6); r = 34 * (1 - t) + 4
        c = 92 - (i % 9) * 6; d.ellipse((x - r, y - r, x + r, y + r), fill=(c, int(c * 0.86), int(c * 0.7)))
im = im.filter(ImageFilter.GaussianBlur(1.5))
im.paste((62, 48, 44), mask=flou(lambda d: d.polygon([(150, 110), (362, 110), (398, 230), (350, 330), (326, 500), (186, 500), (162, 330), (114, 230)], fill=255), 12))
d = ImageDraw.Draw(im)
for _ in range(1500):                                               # fourrure
    x = random.gauss(256, 78); y = random.uniform(96, 500)
    if im.getpixel((int(max(0, min(511, x))), int(y)))[0] > 40:
        c = random.randint(22, 82); d.line((x, y, x + (x - 256) * 0.08 + random.randint(-4, 4), y + random.randint(10, 26)), fill=(c, int(c * 0.8), int(c * 0.74)), width=2)
im.paste((96, 76, 68), mask=flou(lambda d: d.polygon([(214, 200), (298, 200), (316, 300), (196, 300)], fill=190), 14))
im.paste((2, 0, 0), mask=flou(lambda d: (d.polygon([(136, 178), (236, 214), (222, 256), (150, 236)], fill=255), d.polygon([(376, 178), (276, 214), (290, 256), (362, 236)], fill=255),
    d.ellipse((214, 266, 240, 296), fill=255), d.ellipse((272, 266, 298, 296), fill=255)), 5))
im.paste((20, 0, 2), mask=flou(lambda d: d.polygon([(168, 318), (256, 304), (344, 318), (330, 440), (256, 500), (182, 440)], fill=255), 5))
im.paste((168, 26, 40), mask=flou(lambda d: d.polygon([(226, 400), (286, 400), (296, 512), (250, 512)], fill=235), 6))
d = ImageDraw.Draw(im)
dents(d, 172, 340, 320, -14, 66, 1, (214, 198, 156), 10); dents(d, 186, 326, 438, 44, 54, -1, (190, 174, 132), 8)
d.line((258, 410, 268, 512), fill=(104, 12, 22), width=4)
im = im.filter(ImageFilter.GaussianBlur(0.8))
for cx in (194, 318):
    im.paste((200, 20, 8), mask=flou(lambda d: d.ellipse((cx - 20, 204, cx + 20, 240), fill=230), 7))
    im.paste((255, 206, 90), mask=flou(lambda d: d.ellipse((cx - 6, 208, cx + 6, 236), fill=255), 2))
finir(im, "jumpscare_krampus")
