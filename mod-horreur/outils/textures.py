"""Génère les textures d'interface et d'objets (les créatures sont sculptées par creatures.py). Usage : python3 outils/textures.py (nécessite Pillow)."""
import math, random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

A = Path(__file__).resolve().parent.parent / "src/main/resources/assets/guetteur"
T = A / "textures"
random.seed(13)

# Vignette : bords noirs, centre transparent, soupçon de rouge
v = Image.new("RGBA", (256, 256))
for y in range(256):
    for x in range(256):
        d = math.hypot((x - 127.5) / 127.5, (y - 127.5) / 127.5)
        a = max(0, min(1, (d - 0.45) / 0.75))
        v.putpixel((x, y), (int(26 * (1 - a)), 0, 0, int(245 * a ** 1.3)))
v.save(T / "gui/vignette.png")

# Halo de la lampe torche : un cœur chaud, un bord net, et le noir qui se referme autour
h = Image.new("RGBA", (256, 256))
for y in range(256):
    for x in range(256):
        d = math.hypot(x - 127.5, y - 127.5) / 127.5
        coeur = max(0, 1 - (d / 0.62) ** 2.2)
        anneau = math.exp(-((d - 0.6) / 0.06) ** 2) * 0.35
        h.putpixel((x, y), (255, 240, 205, int(46 * min(1, coeur + anneau * 0.6))))
h.save(T / "gui/halo.png")

# Lampe torche : quatre bandes de 4 pixels, métal noir, caoutchouc strié, bague, puis la lentille (éteinte ou allumée)
for nom, lentille in (("lampe_torche", (120, 132, 140)), ("lampe_torche_allumee", (255, 246, 206))):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = random.randint(-5, 5)
            if y < 4:
                b = (46, 48, 52)
            elif y < 8:
                b = (24, 24, 27) if x % 2 else (38, 38, 42)
            elif x < 8:
                b = (128, 26, 28)
            else:
                d = math.hypot(x - 11.5, y - 11.5)
                b = lentille if d < 3.4 else (92, 94, 98)
                if d < 1.5:
                    b = tuple(min(255, c + 40) for c in lentille)
            im.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in b) + (255,))
    im.save(T / f"item/{nom}.png")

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
pixels(["................", "................", "...kkk...kkk....", "..kbbbk.kwbbk...", ".kbwbbbkbwwbbk..", ".kbwwbbbbbwbbk..",
        ".kbbbcbbrbbbdk..", ".kbbbbcrrrbbdk..", "..kbwbbrrbbdk...", "..kbbbcbbcddk...", "...kbbwbbbdk....", "....kbbbcdk.....",
        ".....kbddk......", "......kdk.......", ".......k........", "................"],
       {"k": (22, 40, 70), "b": (112, 176, 220), "w": (232, 248, 255), "c": (168, 214, 240), "d": (62, 112, 168), "r": (168, 26, 44)}, "coeur_glace")
pixels(["................", "...bbbbbbbbb....", "..bllllllllbp...", "..blddddddlbp...", "..bldwllwdlbp...", "..bldlwwldlbp...",
        "..bldlrrldlbp...", "..bldlwwldlbp...", "..bldwllwdlbp...", "..blddddddlbp...", "..bllllllllbp...", "..bllllllllbp...",
        "..bbbbbbbbbbp...", "...pppppppppp...", "....bbbbbbbbb...", "................"],
       {"b": (34, 20, 14), "l": (78, 46, 30), "d": (56, 32, 22), "w": (190, 180, 150), "r": (150, 16, 18), "p": (196, 184, 150)}, "journal")
pixels(["................", "...bbbbbbbbb....", "..byllllllybp...", "..blllgglllbp...", "..bllgllgllbp...", "..blgggggglbp...",
        "..blgowwoglbp...", "..blgowwoglbp...", "..blgowwoglbp...", "..blgggggglbp...", "..bllllllllbp...", "..byllllllybp...",
        "..bbbbbbbbbbp...", "...pppppppppp...", "....bbbbbbbbb...", "................"],
       {"b": (58, 12, 12), "l": (150, 28, 26), "y": (236, 190, 70), "g": (214, 160, 50), "o": (246, 186, 70), "w": (255, 244, 190), "p": (232, 220, 186)}, "livre_veilleur")
pixels(["....s....s......", ".....s....s.....", ".....s....s.....", "....s....s......", "..kkkkkkkkkk....", ".krwwcccwwrrkkk.",
        ".kcwwccwwccrk.k.", ".krrccccccrrk.k.", ".krrrrrrrrrdk.k.", ".krggrggrggdk.k.", ".krrrrrrrrrdkkk.", ".krrrrrrrrrdk...",
        ".kwrwrwrwrwdk...", ".krrrrrrrrddk...", "..kdddddddkk....", "...kkkkkkk......"],
       {"k": (54, 10, 14), "r": (184, 34, 32), "d": (134, 20, 24), "w": (250, 246, 238), "c": (92, 50, 28), "g": (54, 140, 66), "s": (206, 210, 216)}, "chocolat_chaud")
pixels(["................", "....ppppp.......", "...pppppppp.....", "...pkkkkpppp....", "...ppppppkpp....", "...pkkpkkkpp....",
        "...pppppppppp...", "...pkkkkpkkpp...", "....pppppppp....", "....pkkpkkrp....", "....ppppprrr....", "....pkkkprrp....",
        ".....ppppppp....", ".....pp.ppp.....", "................", "................"],
       {"p": (206, 194, 160), "k": (70, 54, 44), "r": (134, 16, 18)}, "page_journal")
pixels(["......ii........", ".....i..i.......", ".....i..i.......", "....iiiiii......", "...iiddddii.....", "...idbbbbdi.....",
        "...ibcwwcbi.....", "...ibcwwcbi.....", "...ibccccbi.....", "...idbccbdi.....", "...iiddddii.....", "....iiiiii......",
        "........i.......", ".........i......", "........i.......", "................"],
       {"i": (92, 88, 92), "d": (48, 44, 50), "b": (30, 96, 120), "c": (80, 190, 210), "w": (222, 250, 250)}, "lanterne")
pixels(["................", "..........kkk...", ".........krrrk..", "........krkkkrk.", "........krk.krk.", "........krkkkrk.",
        ".........krrdk..", "........krrkk...", ".......krdk.....", "......krdk......", ".....krdk.......", "....krdkk.......",
        "...krdkrk.......", "..krdkkk........", "..kkkrk.........", ".....k.........."],
       {"k": (30, 16, 12), "r": (156, 92, 52), "d": (104, 54, 32)}, "cle")

# Jauge de peur : un cœur vide de 23 x 21, puis le même plein, en gris, que le jeu teinte
def coeur(x, y, serre):
    u, w = (x - 11) / (8.7 - serre), (11 - y) / (8.7 - serre)
    return (u * u + w * w - 1) ** 3 - u * u * w ** 3 <= 0
c = Image.new("RGBA", (64, 32))
for y in range(21):
    for x in range(23):
        if coeur(x, y, 0):
            dedans = coeur(x, y, 1.1)
            c.putpixel((x, y), (40, 26, 34, 235) if dedans else (14, 6, 10, 255))
            if dedans:
                g = 255 - max(0, x + y - 17) * 7
                if math.hypot(x - 6.5, y - 6.5) < 1.6:
                    g = 255
                else:
                    g = min(228, g)
                c.putpixel((x + 32, y), (g, g, g, 255))
c.save(T / "gui/peur.png")
