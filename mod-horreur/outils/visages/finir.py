"""Donne à un rendu l'air d'une image prise sur le vif : flou de mouvement, grain, bords noirs, couleurs décalées."""
import numpy as np
from PIL import Image


def zoomer(x, k, tourne=0.0):
    h, l = x.shape[:2]
    im = Image.fromarray(np.clip(x * 255, 0, 255).astype(np.uint8))
    a, c, s = 1 / k, np.cos(tourne), np.sin(tourne)
    cx, cy = l / 2, h / 2
    m = (a * c, a * s, cx - a * (c * cx + s * cy), -a * s, a * c, cy - a * (-s * cx + c * cy))
    return np.asarray(im.transform((l, h), Image.AFFINE, m, Image.BICUBIC), float) / 255


def finir(chemin, sortie, graine=0, elan=0.03, clarte=1.0, froid=0.0):
    r = np.random.default_rng(graine)
    x = np.asarray(Image.open(chemin).convert("RGB"), float) / 255
    h, l = x.shape[:2]
    Y, X = np.mgrid[0:h, 0:l]
    bord = np.hypot((X - l / 2) / (l / 2), (Y - h / 2) / (h / 2))
    # Il se jette vers nous : le centre reste net, les bords filent.
    file = sum(zoomer(x, 1 + elan * k / 7, 0.01 * k / 7) for k in range(8)) / 8
    m = np.clip((bord - 0.25) / 0.6, 0, 1)[..., None]
    x = x * (1 - m) + file * m
    halo = np.asarray(Image.fromarray((x * 255).astype(np.uint8)).resize((l // 16, h // 16), Image.BOX).resize((l, h), Image.BICUBIC), float) / 255
    x = x + 0.16 * halo ** 1.4
    # L'objectif sépare un peu les couleurs.
    x = np.dstack([zoomer(x, 1.005)[..., 0], x[..., 1], zoomer(x, 0.995)[..., 2]])
    gris = x.mean(2, keepdims=True)
    x = gris + (x - gris) * 0.78
    x = np.clip(x * clarte, 0, 1)
    x = x ** 1.12
    x *= np.array([1 - 0.12 * froid, 1, 1 + 0.10 * froid])
    x *= (1 - np.clip(bord - 0.55, 0, 1) ** 1.5 * 1.1)[..., None].clip(0, 1)
    x += r.normal(size=(h, l, 1)) * 0.02 * np.sqrt(np.clip(gris, 0, 1))
    x = np.where(x.max(2, keepdims=True) < 0.02, 0, x)
    im = Image.fromarray(np.clip(x * 255, 0, 255).astype(np.uint8))
    im.quantize(256, Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG).save(sortie, optimize=True)


if __name__ == "__main__":
    import sys
    finir(sys.argv[1], sys.argv[2], int(sys.argv[3]), float(sys.argv[4]))
