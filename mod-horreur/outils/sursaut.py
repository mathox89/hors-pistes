"""Traces laissées à l'écran par un jumpscare : griffures, coulures et bords noirs. Usage : python3 outils/sursaut.py"""
import numpy as np
from PIL import Image

from creatures import SORTIE, fbm, rampe

L, H = 512, 288
rng = np.random.default_rng(5)
X, Y = np.meshgrid(np.arange(L), np.arange(H))
p = np.stack([X / 40, Y / 40, X * 0.0], -1)
n = fbm(p, 1.0, 900, 5)

bord = np.hypot((X - L / 2) / (L / 2), (Y - H / 2) / (H / 2))
sang = rampe(0.86, 1.12, bord + n * 0.42)
# Coulures : elles partent du haut et s'amincissent
for _ in range(26):
    x0 = rng.uniform(0, L)
    long_ = rng.uniform(30, 150) * (0.5 + abs(x0 / L - 0.5) * 1.6)
    axe = x0 + 2.5 * np.sin(Y / rng.uniform(14, 30) + x0)
    large = rng.uniform(1.0, 3.2) * np.clip(1 - Y / long_, 0, 1) ** 0.35
    goutte = np.exp(-((X - axe) ** 2 + (Y - long_) ** 2) / rng.uniform(5, 14))
    sang = np.maximum(sang, np.maximum(rampe(1.0, 0.0, np.abs(X - axe) - large) * (Y < long_), goutte))
# Quatre griffes parallèles, d'un coin à l'autre
griffes = np.zeros((H, L))
for i in range(4):
    x0, y0, x1, y1 = 330 + i * 38, 6 + i * 7, 205 + i * 44, 262 - i * 14
    d = np.array([x1 - x0, y1 - y0], float)
    t = ((X - x0) * d[0] + (Y - y0) * d[1]) / (d @ d)
    ecart = np.abs((X - x0) * d[1] - (Y - y0) * d[0]) / np.hypot(*d) + 5 * np.sin(t * 5) * 0.4 + n * 2.2
    large = 5.2 * np.clip(np.sin(np.pi * np.clip(t, 0, 1)), 0, 1) ** 0.6
    griffes = np.maximum(griffes, rampe(1.4, -0.6, np.abs(ecart) - large) * (t > 0) * (t < 1))
profond = rampe(0.55, 1.0, griffes)
couleur = np.stack([92 + 46 * n, 6 + 6 * n, 8 + 6 * n], -1)
couleur = couleur * (1 - 0.75 * profond)[..., None]
alpha = np.maximum(sang * 0.93, griffes * 0.95)
noir = rampe(0.75, 1.35, bord) * 0.9
couleur = couleur * (1 - noir * 0.8)[..., None]
alpha = np.maximum(alpha, noir)
Image.fromarray(np.dstack([np.clip(couleur, 0, 255), alpha * 255]).astype(np.uint8), "RGBA").save(SORTIE / "textures/gui/sursaut.png", optimize=True)
