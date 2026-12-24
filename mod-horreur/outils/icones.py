"""Dessine les têtes des créatures pour la carte. Usage : python3 outils/icones.py (nécessite Pillow)."""
from pathlib import Path

from PIL import Image

SORTIE = Path(__file__).resolve().parent.parent / "src/main/resources/assets/guetteur/textures/gui/creatures.png"
COULEURS = {".": (0, 0, 0, 0), "k": (16, 14, 18, 255), "g": (74, 70, 80, 255), "b": (240, 240, 240, 255), "r": (196, 24, 28, 255),
            "p": (206, 158, 128, 255), "m": (78, 52, 36, 255), "c": (214, 198, 160, 255), "v": (34, 122, 52, 255), "o": (232, 186, 60, 255)}
# Dans l'ordre des numéros de JumpscarePayload : Guetteur, père Noël, Krampus, lutin, mère Noël.
TETES = ["""
..kkkkkk..
.kkkkkkkk.
.kggggggk.
.kgggggggk
.kbbggbbgk
.kbkggkbgk
.kggggggk.
.kgkkkkgk.
..kcccck..
...kkkk...""", """
...rrrr...
..rrrrrrbb
.rrrrrrrbb
bbbbbbbbb.
.pppppppp.
.pkkppkkp.
.pprppppp.
.bbbbbbbb.
..bbkkbb..
...bbbb...""", """
cc......cc
cc......cc
.cc....cc.
..mmmmmm..
.mmmmmmmm.
.moommoom.
.mmmmmmmm.
..mmkkmm..
..mrrrrm..
...m..m...""", """
......oo..
....vvvo..
...vvvvv..
..vvvvvvv.
.rrrrrrrr.
pgggggggp.
.gbkggkbg.
.gggggggg.
..gckckg..
...gggg...""", """
....bb....
...bbbb...
.bbbbbbbb.
bbbbbbbbbb
bggggggggb
boooggooob
bokoooKoob
bggggggggb
.bgkkkkgb.
..grrrrg.."""]

image = Image.new("RGBA", (50, 10))
for i, tete in enumerate(TETES):
    for y, ligne in enumerate(tete.strip("\n").splitlines()):
        assert len(ligne) == 10, (i, y, ligne)
        for x, c in enumerate(ligne):
            image.putpixel((i * 10 + x, y), COULEURS[c.lower()])
image.save(SORTIE)
