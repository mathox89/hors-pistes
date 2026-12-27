"""Givre sur une vitre (épaisseur, moment d'arrivée, relief) et coup de plume : python givre.py dossier"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter

L, H = 1600, 900
r = np.random.default_rng(12)
epais = np.zeros((H, L), np.float32)
quand = np.full((H, L), 9.0, np.float32)
X, Y = np.meshgrid(np.arange(L), np.arange(H))


def bruit(taille, graine):
    b = np.random.default_rng(graine).normal(size=(H, L))
    b = gaussian_filter(b, taille, mode="wrap")
    return (b - b.mean()) / b.std()


courbe = bruit(70, 1)


class Couche:
    """Traits d'une même époque, dessinés deux fois plus grands puis réduits."""

    def __init__(self):
        self.im = Image.new("L", (L * 2, H * 2), 0)
        self.d = ImageDraw.Draw(self.im)

    def trait(self, a, b, large, force):
        self.d.line([(a[0] * 2, a[1] * 2), (b[0] * 2, b[1] * 2)], fill=int(255 * min(1, force)), width=max(1, round(large * 2)))


N = 24
couches = [Couche() for _ in range(N)]


def poser(a, b, large, force, t):
    couches[min(N - 1, max(0, int(t * N)))].trait(a, b, large, force)


def fougere(x, y, angle, longueur, t0, vitesse, rang=0, cote=0):
    """Une tige qui s'incurve et porte des barbes à soixante degrés, comme la vraie glace."""
    pas = 7 if rang == 0 else 5
    n = int(longueur / pas)
    ecart = 9 if rang == 0 else 6
    for i in range(n):
        reste = 1 - i / n
        px, py = int(np.clip(x, 0, L - 1)), int(np.clip(y, 0, H - 1))
        angle += courbe[py, px] * 0.020 + r.normal() * 0.018 + cote * 0.012
        nx, ny = x + np.cos(angle) * pas, y + np.sin(angle) * pas
        t = t0 + i * pas * vitesse
        poser((x, y), (nx, ny), (1.9 if rang == 0 else 1.4) * (0.35 + 0.65 * reste), (0.78, 0.72, 0.55)[rang], t)
        if rang < 2 and i % max(1, ecart // pas) == 0 and i > 0:
            for s in (-1, 1):
                if r.random() < 0.93:
                    fougere(x, y, angle + s * (1.02 + r.normal() * 0.05), longueur * (0.34 if rang == 0 else 0.26) * reste ** 0.8 * r.uniform(0.65, 1.1) + 5, t, vitesse * 1.25, rang + 1, -s)
        x, y = nx, ny


for k in range(150):
    c = r.integers(4)
    u = r.random()
    if c == 0:
        p, a = (u * L, -4), np.pi / 2
    elif c == 1:
        p, a = (u * L, H + 4), -np.pi / 2
    elif c == 2:
        p, a = (-4, u * H), 0
    else:
        p, a = (L + 4, u * H), np.pi
    # Dans les coins, la glace est plus ancienne et va plus loin.
    coin = abs(u - 0.5) * 2
    fougere(*p, a + r.normal() * 0.45, r.uniform(150, 330) + 240 * coin * r.random(), r.uniform(0.0, 0.22), 1 / 620)
# Quelques étoiles au milieu, tard venues.
for k in range(26):
    x, y = r.uniform(0.1, 0.9) * L, r.uniform(0.1, 0.9) * H
    a = r.uniform(0, 1)
    d = 1 - max(abs(x / L - 0.5), abs(y / H - 0.5)) * 2
    for b in range(6):
        fougere(x, y, a + b * np.pi / 3, r.uniform(28, 90) * (1.1 - 0.6 * d), 0.42 + 0.40 * d, 1 / 500, 1)

for i, c in enumerate(couches):
    a = np.asarray(c.im.resize((L, H), Image.LANCZOS), np.float32) / 255
    neuf = a > 0.05
    quand = np.where(neuf & (quand > 8), (i + 0.5) / N, quand)
    epais = np.maximum(epais, a)
# Voile entre les cristaux : plus dense près des bords.
bord = np.maximum(abs(X / L - 0.5), abs(Y / H - 0.5)) * 2
voile = np.clip((bord - 0.42) / 0.58, 0, 1) ** 1.3 * (0.42 + 0.16 * bruit(5, 3) + 0.12 * bruit(1.3, 4))
voile = np.clip(voile + 0.35 * gaussian_filter(epais, 6), 0, 0.72)
connu = quand < 8
poids = gaussian_filter(connu.astype(np.float32), 22) + 1e-4
lisse = gaussian_filter(np.where(connu, quand, 0), 22) / poids
loin = np.clip(1.02 - bord, 0, 1)
k = np.clip(poids / 0.25, 0, 1) ** 1.5
fond = lisse * k + (0.12 + 0.95 * loin) * (1 - k)
quand = np.where(connu, quand, fond)
quand = np.clip(gaussian_filter(quand, 1.2) + 0.02 * bruit(3, 8), 0, 1)
total = np.clip(np.maximum(epais, voile), 0, 1)
relief = np.clip(gaussian_filter(epais, 0.9) * 0.8 + gaussian_filter(epais, 5) * 0.5 + 0.05 * bruit(2, 6) * voile, 0, 1)
Image.fromarray((np.dstack([total, quand, relief]) * 255).astype(np.uint8)).save(sys.argv[1] + "/givre.png", optimize=True)

# Coup de plume : blanc, teinté par le jeu. Épais au départ, il accroche et il coule.
l, h = 1024, 192
x = np.linspace(0, 1, l)
u, v = np.meshgrid(x, np.arange(h))
r = np.random.default_rng(4)
tremble = gaussian_filter(r.normal(size=l), 40) * 26
milieu = 96 - 46 * (x - 0.5) + tremble
large = 9 + 6 * np.sin(np.pi * x ** 0.6) + gaussian_filter(r.normal(size=l), 6) * 4
large *= np.clip(x / 0.012, 0, 1) * np.clip((1 - x) / 0.10, 0, 1) ** 0.6
trait = np.clip((large - abs(v - milieu)) / 1.6 + 0.5, 0, 1)
poils = gaussian_filter(r.normal(size=(h, l)), (0.8, 60))
poils = (poils - poils.min()) / np.ptp(poils)
trait *= np.clip(1.25 - np.clip((u - 0.45) / 0.55, 0, 1) * (poils * 2.0 - 0.35), 0, 1)
for a, b, e in ((0.09, 62, 4.0), (0.13, 30, 2.6), (0.31, 44, 3.2), (0.55, 26, 2.4)):
    m = int(a * l)
    haut = milieu[m]
    d = np.clip((v - haut) / b, 0, 1)
    goutte = e * (0.55 + 0.75 * d ** 4)
    trait = np.maximum(trait, np.clip((goutte - abs(np.arange(l) - m)) / 1.4 + 0.5, 0, 1) * (v > haut) * np.clip((haut + b - v) / 2 + 1, 0, 1))
image = np.zeros((h, l, 4), np.uint8)
image[..., :3] = 255
image[..., 3] = np.clip(trait * 255, 0, 255)
Image.fromarray(image).save(sys.argv[1] + "/trait.png", optimize=True)
