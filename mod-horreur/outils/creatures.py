"""Sculpte les créatures : maillages (assets/guetteur/maillages/*.bin) et textures haute définition.

Usage : python3 outils/creatures.py (nécessite numpy et Pillow)

Repère de Minecraft : 16 unités par bloc, y vers le bas, sol à y = 24, la créature regarde vers -z.
Chaque surface est une grille de points rattachée à un os. La couleur de chaque texel est calculée à partir de sa
position en 3D : le grain de la peau, les plis et les taches ne s'interrompent donc pas aux coutures.
"""
import math
import struct
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

SORTIE = Path(__file__).resolve().parent.parent / "src/main/resources/assets/guetteur"
MARGE = 2


# ---------------------------------------------------------------- Bruit

def _hash(i, graine):
    h = (i[..., 0] * 374761393 + i[..., 1] * 668265263 + i[..., 2] * 1440662683 + graine * 982451653) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 15)) * 0x5BD1E995) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFFFF) / float(0xFFFFFF)


def bruit(p, graine=0):
    """Bruit de valeur 3D dans [-1, 1]."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    f = f * f * (3 - 2 * f)
    r = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1]) * (f[..., 2] if dz else 1 - f[..., 2])
                r = r + w * _hash(i + np.array([dx, dy, dz]), graine)
    return r * 2 - 1


def fbm(p, freq=1.0, graine=0, octaves=4):
    s, a = 0, 0.55
    p = p * np.asarray(freq, float)
    for o in range(octaves):
        s = s + a * bruit(p, graine + o * 17)
        p = p * 2.07 + 3.1
        a *= 0.5
    return s


def veines(p, freq, graine, finesse=14):
    """Lignes fines et ramifiées, 1 au centre de la ligne."""
    return np.clip(1 - np.abs(fbm(p, freq, graine, 3)) * finesse, 0, 1)


def rampe(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def meler(c, couleur, k):
    return c + (np.asarray(couleur, float) - c) * np.clip(k, 0, 1)[..., None]


def uni(p, couleur):
    return np.ones(p.shape) * np.asarray(couleur, float)


# ---------------------------------------------------------------- Matières : (p, s, t) -> couleur, relief

def sang(c, p, graine, quantite=0.0, freq=0.35):
    m = rampe(0.22 - quantite, 0.42 - quantite, fbm(p, (freq, freq * 0.45, freq), graine, 5))
    return meler(c, (58, 5, 7), m * 0.88)


def peau_noire(p, s, t):
    n = fbm(p, 0.8, 1, 5)
    c = uni(p, (56, 50, 51)) + n[..., None] * 26
    c = meler(c, (112, 92, 90), rampe(0.05, 0.6, fbm(p, 0.35, 5)) * 0.5)
    v = veines(p, 0.33, 9)
    c = meler(c, (18, 10, 18), v * 0.7)
    plis = fbm(p, (1.2, 4.2, 1.2), 21, 3)
    return c, n * 0.7 + v * 0.35 + plis * 0.55


def peau_livide(p, s, t):
    n = fbm(p, 0.9, 31, 5)
    c = uni(p, (171, 162, 146)) + n[..., None] * 24
    c = meler(c, (120, 104, 122), rampe(0.0, 0.5, fbm(p, 0.4, 33)) * 0.55)
    c = meler(c, (128, 130, 96), rampe(0.1, 0.6, fbm(p, 0.5, 35)) * 0.4)
    v = veines(p, 0.42, 37, 17)
    c = meler(c, (62, 48, 78), v * 0.62)
    f = veines(p, 1.1, 41, 26)
    c = meler(c, (70, 48, 44), f * 0.5)
    return c, n * 0.5 + v * 0.4 - f * 0.5


def peau_humaine(p, s, t):
    n = fbm(p, 1.1, 51, 5)
    c = uni(p, (172, 128, 112)) + n[..., None] * 30
    c = meler(c, (142, 48, 42), rampe(0.0, 0.5, fbm(p, 0.5, 53)) * 0.6)
    c = meler(c, (104, 88, 92), rampe(0.1, 0.6, fbm(p, 0.45, 55)) * 0.45)
    rides = fbm(p, (0.7, 3.6, 0.7), 57, 3)
    pores = bruit(p * 9, 58)
    c = meler(c, (74, 34, 30), rampe(0.15, 0.6, -rides) * 0.5)
    v = veines(p, 0.6, 59, 22)
    return meler(c, (110, 28, 36), v * 0.4), rides * 0.9 + pores * 0.14 + n * 0.3


def chair(p, s, t):
    n = fbm(p, 1.4, 61, 4)
    return uni(p, (74, 10, 16)) + n[..., None] * 34, n


def feutre(p, s, t):
    trame = bruit(p * np.array([7, 7, 7]), 71) * 0.5 + bruit(p * 13, 72) * 0.5
    plis = fbm(p, (0.42, 0.16, 0.42), 73, 4)
    c = uni(p, (92, 13, 16)) * (1 + plis[..., None] * 0.75) + trame[..., None] * 14
    c = meler(c, (34, 22, 17), rampe(-0.1, 0.5, fbm(p, 0.3, 75, 5)) * 0.75)
    return sang(c, p, 77, 0.1), plis * 1.8 + trame * 0.22


def toile(p, s, t):
    trame = np.sin(p[..., 1] * 11) * np.sin((p[..., 0] + p[..., 2]) * 11) * 0.5
    plis = fbm(p, (0.35, 0.2, 0.35), 81, 4)
    c = uni(p, (92, 62, 42)) * (1 + plis[..., None] * 0.6) + trame[..., None] * 9
    return sang(c, p, 83, 0.1, 0.25), plis * 1.7 + trame * 0.3


def fourrure_blanche(p, s, t):
    n = fbm(p, (3.2, 1.5, 3.2), 91, 4)
    c = uni(p, (164, 154, 136)) + n[..., None] * 62
    c = meler(c, (92, 72, 48), rampe(-0.1, 0.5, fbm(p, 0.6, 93)) * 0.65)
    return sang(c, p, 95, 0.12), n * 1.6


def cuir(p, s, t):
    n = fbm(p, 1.6, 101, 5)
    c = uni(p, (30, 23, 20)) + n[..., None] * 18
    f = veines(p, 1.2, 103, 16)
    return meler(c, (74, 58, 46), f * 0.45), n - f * 0.6


def poil(p, s, t):
    n = fbm(p, (4.5, 0.8, 4.5), 111, 4)
    c = uni(p, (44, 34, 29)) + n[..., None] * 42
    c = meler(c, (92, 70, 52), rampe(0.2, 0.7, fbm(p, 0.4, 113)) * 0.35)
    return c, n * 1.7


def corne(p, s, t):
    anneaux = np.sin(t * 95 + fbm(p, 0.8, 121) * 1.6)
    n = fbm(p, (3, 3, 3), 123, 4)
    c = uni(p, (92, 76, 58)) + (anneaux * 15 + n * 26)[..., None]
    return meler(c, (24, 19, 17), rampe(0.35, 1.0, t)), anneaux * 1.1 + n * 0.5


def dent(p, s, t):
    n = fbm(p + s[..., None] * 3, 1.8, 131, 3)
    c = uni(p, (206, 188, 142)) + n[..., None] * 24
    c = meler(c, (92, 54, 32), rampe(0.45, 0.0, t) * 0.85)
    return meler(c, (112, 12, 14), rampe(0.1, 0.5, n) * 0.4), n * 0.4


def griffe(p, s, t):
    n = fbm(p, 1.6, 141, 3)
    return uni(p, (36, 28, 24)) + n[..., None] * 20 + t[..., None] * 26, n * 0.6


def fer(p, s, t):
    n = fbm(p, 2.2, 151, 4)
    c = uni(p, (92, 94, 100)) + n[..., None] * 42
    return meler(c, (102, 52, 26), rampe(0.05, 0.5, fbm(p, 0.9, 153)) * 0.75), n


def laiton(p, s, t):
    n = fbm(p, 1.8, 161, 4)
    c = uni(p, (172, 128, 46)) + n[..., None] * 46
    return meler(c, (60, 44, 24), rampe(0.05, 0.6, fbm(p, 1.1, 163)) * 0.7), n * 0.8


def langue(p, s, t):
    n = fbm(p, (3, 1.5, 1.5), 171, 4)
    return uni(p, (136, 26, 38)) + n[..., None] * 38, n


def meche_blanche(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 181)
    c = uni(p, (180, 172, 156)) + n[..., None] * 40
    return meler(c, (112, 14, 18), rampe(0.35, 0.95, t + n * 0.25) * 0.85), n * 0.7


def meche_propre(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 191)
    return uni(p, (176, 166, 148)) + n[..., None] * 44, n * 0.7


def meche_noire(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 201)
    return uni(p, (40, 31, 27)) + n[..., None] * 20 + t[..., None] * 34, n * 0.7


def cheveu(p, s, t):
    return uni(p, (16, 14, 16)), s * 0


def oeil_blanc(p, s, t):
    return uni(p, (255, 250, 232)), s * 0


def oeil_braise(p, s, t):
    return uni(p, (205, 122, 22)), s * 0


def halo(p, s, t):
    """Lueur qui s'éteint du centre vers le bord du disque."""
    return uni(p, (112, 58, 9)) * ((1 - t) ** 2.4)[..., None], s * 0


def oeil_rouge(p, s, t):
    c = uni(p, (255, 92, 20))
    # Pupille horizontale, comme celle d'une chèvre.
    return c, s * 0


def globe(p, s, t):
    v = veines(p, 1.6, 211, 9)
    return meler(uni(p, (172, 158, 140)), (130, 16, 18), v * 0.8), s * 0


def oeil_givre(p, s, t):
    """Œil d'aveugle, laiteux, sans pupille."""
    v = veines(p, 2.2, 213, 8)
    return meler(uni(p, (168, 206, 222)), (70, 104, 130), v * 0.8), s * 0


def peau_noyee(p, s, t):
    """Chair gorgée d'eau puis gelée : bleu gris, marbrée, givrée par plaques."""
    n = fbm(p, 0.9, 401, 5)
    c = uni(p, (124, 146, 158)) + n[..., None] * 26
    c = meler(c, (66, 78, 104), rampe(0.0, 0.5, fbm(p, 0.4, 403)) * 0.65)
    c = meler(c, (88, 104, 92), rampe(0.15, 0.6, fbm(p, 0.5, 405)) * 0.4)
    v = veines(p, 0.42, 407, 15)
    c = meler(c, (34, 34, 66), v * 0.7)
    givre = rampe(0.12, 0.5, fbm(p, (1.3, 1.6, 1.3), 409, 4))
    c = meler(c, (206, 226, 236), givre * 0.6)
    f = veines(p, 1.0, 411, 26)
    c = meler(c, (40, 46, 62), f * 0.45)
    return c, n * 0.5 + v * 0.35 + givre * 0.35 - f * 0.5


def linceul(p, s, t):
    """Chemise de nuit trempée, raidie par le gel."""
    plis = fbm(p, (1.1, 0.16, 1.1), 421, 4)
    c = uni(p, (138, 148, 150)) * (1 + 0.42 * plis[..., None])
    c = meler(c, (58, 66, 62), rampe(0.05, 0.5, fbm(p, 0.35, 423)) * 0.6)
    c = meler(c, (214, 230, 238), rampe(0.2, 0.55, fbm(p, 1.2, 425)) * 0.55)
    return sang(c, p, 427, -0.12, 0.28), plis * 1.1


def glace(p, s, t):
    n = fbm(p, (0.9, 0.5, 0.9), 431, 4)
    c = uni(p, (128, 178, 206)) + n[..., None] * 46
    c = meler(c, (232, 246, 252), rampe(0.45, 1.0, np.clip(t, 0, 1)) * 0.6 + rampe(0.1, 0.4, n) * 0.3)
    return c, n * 0.4


def cheveu_mouille(p, s, t):
    return meler(uni(p, (13, 15, 19)), (92, 112, 124), rampe(0.72, 1, np.clip(t, 0, 1)) * 0.5), s * 0


LUMINEUX = {oeil_braise, halo, oeil_blanc, oeil_rouge, oeil_givre}


# ---------------------------------------------------------------- Géométrie

def catmull(points, sub):
    p = np.asarray(points, float)
    q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    r = []
    for i in range(1, len(q) - 2):
        for k in range(sub):
            t = k / sub
            r.append(0.5 * (2 * q[i] + (q[i + 1] - q[i - 1]) * t + (2 * q[i - 1] - 5 * q[i] + 4 * q[i + 1] - q[i + 2]) * t * t
                            + (3 * q[i] - q[i - 1] - 3 * q[i + 1] + q[i + 2]) * t ** 3))
    r.append(p[-1])
    return np.array(r)


def quads(k):
    return np.stack([k[:-1, :-1], k[1:, :-1], k[1:, 1:], k[:-1, 1:]], -1).reshape(-1, 4)


def pas(n):
    """Un indice sur deux, extrémités comprises."""
    return np.unique(np.r_[np.arange(0, n, 2), n - 1])


class Creature:
    cote = 1024

    def __init__(self, nom, graine):
        self.nom = nom
        self.os_ = []
        self.surfaces = []
        self.rng = np.random.default_rng(graine)

    def os(self, nom, parent, pivot, rotation=(0, 0, 0)):
        self.os_.append((nom, parent or "", pivot, rotation))

    def surface(self, os, P, centres, mat, finesse=1.0, partage=None, taches=(), boucle=True, alpha=None, ombre=None):
        """P : grille (anneaux, colonnes, 3). « centres » oriente les normales vers l'extérieur."""
        if boucle:
            Q = np.concatenate([P[:, -2:-1], P, P[:, 1:2]], 1)
            du = (Q[:, 2:] - Q[:, :-2])
        else:
            du = np.gradient(P, axis=1)
        dv = np.gradient(P, axis=0)
        N = np.cross(du, dv)
        radial = P - centres
        l = np.linalg.norm(N, axis=-1, keepdims=True)
        N = np.where(l > 1e-6, N / np.maximum(l, 1e-6), radial / np.maximum(np.linalg.norm(radial, axis=-1, keepdims=True), 1e-6))
        if boucle:
            N = N * np.where((N * radial).sum(-1, keepdims=True) < 0, -1, 1)
        self.surfaces.append(dict(os=os, P=P, N=N, mat=mat, finesse=finesse, partage=partage, taches=taches, alpha=alpha, ombre=ombre))

    def tube(self, os, points, rayons, mat, cotes=12, sub=4, relief=0.0, freq=0.6, **o):
        """Tube de section elliptique (rayon latéral, rayon avant-arrière) le long d'une courbe lisse."""
        rayons = np.array([(r, r) if np.isscalar(r) else r for r in rayons], float)
        C = catmull(points, sub)
        R = np.maximum(catmull(rayons, sub), 0.01)
        T = np.gradient(C, axis=0)
        T /= np.maximum(np.linalg.norm(T, axis=1, keepdims=True), 1e-9)
        ref = np.array([0, 0, 1.0]) if abs(T[:, 2].mean()) < 0.75 else np.array([0, 1.0, 0])
        A = np.cross(ref, T)
        A /= np.maximum(np.linalg.norm(A, axis=1, keepdims=True), 1e-9)
        B = np.cross(T, A)
        ang = np.linspace(0, 2 * np.pi, cotes + 1)
        P = C[:, None] + A[:, None] * (np.sin(ang)[None, :, None] * R[:, None, :1]) + B[:, None] * (np.cos(ang)[None, :, None] * R[:, None, 1:])
        centres = np.repeat(C[:, None], cotes + 1, 1)
        if relief:
            d = P - centres
            P = P + d / np.maximum(np.linalg.norm(d, axis=-1, keepdims=True), 1e-6) * (fbm(P + len(self.surfaces), freq, 7, 3) * relief)[..., None]
        self.surface(os, P, centres, mat, **o)

    def boule(self, os, centre, rayons, mat, nu=16, nv=12, sculpture=(), relief=0.0, freq=0.6, plafond=None, plancher=None, **o):
        """Ellipsoïde sculpté : chaque élément de « sculpture » = (point, portée, hauteur). Couture dans le dos."""
        centre = np.asarray(centre, float)
        a = np.linspace(0, 2 * np.pi, nu + 1)[None, :]
        b = np.linspace(0, np.pi, nv + 1)[:, None]
        D = np.stack([np.sin(a) * np.sin(b), -np.cos(b) * np.ones_like(a), np.cos(a) * np.sin(b)], -1)
        P = centre + D * np.asarray(rayons, float)
        E = np.zeros(P.shape[:2])
        for c, r, h in sculpture:
            E += h * np.exp(-((P - np.asarray(c, float)) ** 2).sum(-1) / (r * r))
        if relief:
            E += fbm(P + len(self.surfaces), freq, 7, 3) * relief
        P = P + D * E[..., None]
        if plancher is not None:
            P[..., 1] = np.minimum(P[..., 1], plancher)
        if plafond is not None:
            P[..., 1] = np.maximum(P[..., 1], plafond)
        self.surface(os, P, np.broadcast_to(centre, P.shape), mat, **o)

    def dents(self, os, y, cz, rx, rz, sens, longueur, n, ouverture=1.25, rayon=0.34, avance=0.0, mat=None):
        """Rangée de crocs irréguliers le long d'un arc ; sens = 1 vers le bas, -1 vers le haut."""
        for i in range(n):
            a = -ouverture + 2 * ouverture * i / (n - 1) + self.rng.uniform(-0.04, 0.04)
            l = longueur * self.rng.uniform(0.6, 1.2) * (1.15 if i % 4 == 1 else 0.85)
            x, z = math.sin(a) * rx, cz - math.cos(a) * rz
            dx, dz = self.rng.uniform(-0.18, 0.18, 2)
            self.tube(os, [(x, y - sens * 0.3, z), (x + dx, y + sens * l * 0.5, z - 0.12 - avance), (x + dx * 0.4, y + sens * l, z + 0.12)],
                      [rayon, rayon * 0.72, 0.03], mat or dent, 6, 2, partage="dent%d" % (i % 4), finesse=2.2)

    def meche(self, os, depart, direction, longueur, epaisseur, mat, chute=0.3, onde=0.25):
        p = np.asarray(depart, float)
        d = np.asarray(direction, float)
        d = d / max(np.linalg.norm(d), 1e-6)
        pts, r = [p], [epaisseur]
        for k in range(1, 4):
            d = d + np.array([0, chute, 0]) + self.rng.uniform(-onde, onde, 3)
            d /= np.linalg.norm(d)
            pts.append(pts[-1] + d * longueur / 3)
            r.append(epaisseur * (1 - k / 3.15))
        k = self.rng.integers(6)
        self.tube(os, pts, r, mat, 3, 1, partage="%s%d" % (mat.__name__, k), finesse=1.6)

    def main(self, os, cote, taille, mat, doigt=4.2, y=0.0, griffes=True):
        """Paume, quatre doigts et un pouce recourbés, terminés par des griffes ou de simples bouts arrondis."""
        t = taille
        self.boule(os, (0, y + 1.3 * t, 0), (0.75 * t, 1.6 * t, 1.25 * t), mat, 12, 8, relief=0.18, freq=1.1)
        for i in range(5):
            pouce = i == 4
            z = (-1.0 + i * 0.66) * t if not pouce else -1.1 * t
            y0 = y + (2.3 if not pouce else 0.8) * t
            l = doigt * (1, 1.12, 1.05, 0.85, 0.7)[i] * t / 1.1
            ouv = z * 0.22 if not pouce else -0.75
            x = -cote * (0.1 + 0.1 * i)
            pts = [(0, y0, z), (cote * 0.35, y0 + l * 0.36, z + ouv * 0.5), (cote * 0.15 + x, y0 + l * 0.7, z + ouv * 0.8), (x * 2.2 - cote * 0.3, y0 + l, z + ouv)]
            self.tube(os, pts, [0.42 * t, 0.36 * t, 0.33 * t, 0.2 * t], mat, 7, 3, relief=0.05, finesse=1.4)
            for k in (1, 2):
                self.boule(os, pts[k], (0.43 * t,) * 3, mat, 7, 5, partage="phalange", finesse=1.4)
            b = np.array(pts[3])
            if not griffes:
                self.boule(os, b, (0.24 * t,) * 3, mat, 7, 5, partage="phalange")
                continue
            self.tube(os, [b + (0, -0.35, 0), b + (-cote * 0.1, 0.55 * t, 0), b + (-cote * 0.5 * t, 1.35 * t, -0.05)], [0.25 * t, 0.19 * t, 0.02], griffe, 6, 2, partage="griffe", finesse=2)

    # ------------------------------------------------------------ Export

    def _placer(self, res):
        """Range les surfaces dans l'atlas par étagères ; renvoie None si ça ne tient pas."""
        T = self.cote
        blocs, rects = [], {}
        for i, s in enumerate(self.surfaces):
            cle = s["partage"] or i
            if cle in rects:
                continue
            rects[cle] = None
            P = s["P"]
            w = np.linalg.norm(np.diff(P, axis=1), axis=-1).sum(1).max() * res * s["finesse"]
            h = np.linalg.norm(np.diff(P, axis=0), axis=-1).sum(0).max() * res * s["finesse"]
            blocs.append((int(max(4, min(w, T - 8))), int(max(4, min(h, T - 8))), cle, i))
        blocs.sort(key=lambda b: -b[1])
        x = y = etage = 0
        for w, h, cle, i in blocs:
            if x + w + 2 * MARGE > T:
                x, y, etage = 0, y + etage, 0
            if y + h + 2 * MARGE > T:
                return None
            rects[cle] = (x + MARGE, y + MARGE, w, h, i)
            x += w + 2 * MARGE
            etage = max(etage, h + 2 * MARGE)
        return rects

    def _peindre(self, s, w, h):
        """Couleur de chaque texel, relief éclairé compris."""
        P = s["P"]
        m, n = P.shape[0] - 1, P.shape[1] - 1
        u = np.clip((np.arange(-MARGE, w + MARGE) + 0.5) / w, 0, 1)
        v = np.clip((np.arange(-MARGE, h + MARGE) + 0.5) / h, 0, 1)
        S, V = np.meshgrid(u, v)
        i, j = np.minimum((V * m).astype(int), m - 1), np.minimum((S * n).astype(int), n - 1)
        fi, fj = (V * m - i)[..., None], (S * n - j)[..., None]
        X = P[i, j] * (1 - fi) * (1 - fj) + P[i + 1, j] * fi * (1 - fj) + P[i, j + 1] * (1 - fi) * fj + P[i + 1, j + 1] * fi * fj
        N = s["N"]
        ny = (N[i, j] * (1 - fi) * (1 - fj) + N[i + 1, j] * fi * (1 - fj) + N[i, j + 1] * (1 - fi) * fj + N[i + 1, j + 1] * fi * fj)[..., 1]
        # Décalage propre à l'os : deux membres symétriques n'ont pas les mêmes défauts.
        c, relief = s["mat"](X + zlib.crc32(s["os"].encode()) % 97, S, V)
        if s["mat"] not in LUMINEUX:
            gy, gx = np.gradient(relief)
            force = 1.0 * s["finesse"]
            c = c * np.clip(1 + (gx * 0.6 - gy) * 1.7 / force ** 0.5, 0.45, 1.6)[..., None]
            c = c * (1 - 0.28 * np.clip(ny, 0, 1))[..., None]   # dessous plus sombres
            for p, r, couleur, k in s["taches"]:
                d = ((X - np.asarray(p, float)) ** 2).sum(-1) / (r * r)
                c = meler(c, couleur, k * np.exp(-d * d))
            if s["ombre"] is not None:
                c = c * s["ombre"](X, S, V)[..., None]
        a = np.ones(S.shape) * 255 if s["alpha"] is None else s["alpha"](X, S, V)
        return np.dstack([np.clip(c, 0, 255), a]).astype(np.uint8)

    def exporter(self):
        res, rects = 16.0, None
        while rects is None:
            res *= 0.96
            rects = self._placer(res)
        atlas = np.zeros((self.cote, self.cote, 4), np.uint8)
        yeux = np.zeros_like(atlas)
        for x, y, w, h, i in rects.values():
            s = self.surfaces[i]
            t = self._peindre(s, w, h)
            zone = (slice(y - MARGE, y + h + MARGE), slice(x - MARGE, x + w + MARGE))
            atlas[zone] = t
            if s["mat"] in LUMINEUX:
                yeux[zone] = t
        (SORTIE / "maillages").mkdir(exist_ok=True)
        Image.fromarray(atlas).save(SORTIE / f"textures/entity/{self.nom}.png", optimize=True)
        Image.fromarray(yeux).save(SORTIE / f"textures/entity/{self.nom}_yeux.png", optimize=True)

        def chaine(t):
            b = t.encode()
            return struct.pack(">H", len(b)) + b
        f = bytearray(struct.pack(">i", len(self.os_)))
        total = total_loin = 0
        for nom, parent, pivot, rot in self.os_:
            sommets, faces, loin, lueurs = [], [], [], []
            for i, s in enumerate(self.surfaces):
                if s["os"] != nom:
                    continue
                x, y, w, h, _ = rects[s["partage"] or i]
                P, N = s["P"], s["N"]
                a, b = P.shape[:2]
                V, U = np.meshgrid(np.linspace(0, 1, a), np.linspace(0, 1, b), indexing="ij")
                base = sum(len(z) for z in sommets)
                sommets.append(np.dstack([P / 16, N, (x + U * w) / self.cote, (y + V * h) / self.cote]).reshape(-1, 8))
                k = base + np.arange(a * b).reshape(a, b)
                faces.append(quads(k))
                # Version allégée pour les créatures éloignées : un point sur deux, une seule arête par mèche.
                fine = a <= 5 and b <= 5
                loin.append(quads(k[::a - 1] if fine else k[pas(a)][:, pas(b)]))
                if s["mat"] in LUMINEUX:
                    lueurs.append(quads(k))
            f += chaine(nom) + chaine(parent) + struct.pack(">6f", *pivot, *rot)
            S = np.concatenate(sommets) if sommets else np.zeros((0, 8))
            f += struct.pack(">i", len(S)) + S.astype(">f4").tobytes()
            for liste in (faces, loin, lueurs):
                F = np.concatenate(liste) if liste else np.zeros((0, 4))
                f += struct.pack(">i", len(F)) + F.astype(">i4").tobytes()
            total += sum(len(q) for q in faces)
            total_loin += sum(len(q) for q in loin)
        (SORTIE / f"maillages/{self.nom}.bin").write_bytes(f)
        print(f"{self.nom} : {total} faces ({total_loin} de loin), {res:.1f} texels par unité")


# ---------------------------------------------------------------- Éléments communs

def squelette(c, bassin, torse, tete, epaule, bras, avant_bras, hanche, cuisse, tibia, machoire):
    c.os("bassin", None, (0, bassin, 0))
    c.os("torse", "bassin", (0, 0, 0))
    c.os("tete", "torse", tete)
    c.os("machoire", "tete", machoire)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.os("bras_" + nom, "torse", (k * epaule[0], epaule[1], epaule[2]))
        c.os("avant_bras_" + nom, "bras_" + nom, (0, bras, 0))
        c.os("main_" + nom, "avant_bras_" + nom, (0, avant_bras, 0))
        c.os("cuisse_" + nom, "bassin", (k * hanche, 0, 0))
        c.os("tibia_" + nom, "cuisse_" + nom, (0, cuisse, 0))
        c.os("pied_" + nom, "tibia_" + nom, (0, tibia, 0))


def cotes(c, mat, n, y0, pas, rx, rz, epaisseur):
    """Côtes saillantes, de la colonne au sternum, et vertèbres."""
    for i in range(n):
        e = 1 - 0.09 * abs(i - 1.5)
        for k in (-1, 1):
            pts = []
            for j in range(7):
                a = 0.12 + j / 6 * 2.55
                pts.append((k * math.sin(a) * rx * e, y0 + i * pas + 1.5 * math.sin(a * 0.62) ** 2, math.cos(a) * rz * e))
            c.tube("torse", pts, [epaisseur * v for v in (0.7, 1, 1.05, 1, 0.95, 0.8, 0.45)], mat, 6, 2)
    for i in range(int(n * pas / 1.05) + 5):
        c.boule("torse", (0, y0 - 1.2 + i * 1.05, rz * 0.98), (0.42, 0.42, 0.62), mat, 7, 5, partage="vertebre")


def yeux(c, x, y, z, r, mat, r_globe=0):
    for k in (-1, 1):
        if r_globe:
            c.boule("tete", (k * x, y, z + r_globe * 0.75), (r_globe,) * 3, globe, 10, 8, finesse=1.5)
        c.boule("tete", (k * x, y, z), (r, r, r * 0.6), mat, 8, 6, partage="pupille")


# ---------------------------------------------------------------- Le Guetteur

def guetteur():
    c = Creature("guetteur", 13)
    squelette(c, 4, 14, (0, -15, -0.6), (4.3, -12.4, 0.2), 11, 11, 1.9, 10, 9, (0, -2.7, 0.9))
    P = peau_noire
    # Bassin osseux, ventre creusé, cage thoracique
    c.tube("bassin", [(0, -2, 0), (0, 0, 0), (0, 1.7, 0)], [(2.4, 1.6), (3.1, 1.9), (1.7, 1.3)], P, 14, 4, relief=0.35)
    c.tube("torse", [(0, 0.6, 0), (0, -3, 0.4), (0, -6.5, 0.2), (0, -10, 0), (0, -12.6, 0.1), (0, -13.9, 0)],
           [(2.6, 1.6), (1.95, 1.2), (3.2, 2.2), (3.7, 2.4), (3.2, 1.7), (1.2, 1.0)], P, 18, 6, relief=0.3)
    cotes(c, P, 7, -12.0, 1.2, 3.85, 2.6, 0.36)
    for k in (-1, 1):
        c.tube("torse", [(k * 0.4, -12.4, -1.7), (k * 2.4, -12.9, -1.6), (k * 4.4, -12.7, -0.2)], [0.3, 0.36, 0.4], P, 7, 3)
        c.boule("torse", (k * 2.0, -10.4, 2.1), (1.3, 2.1, 0.45), P, 10, 8)
        for j in range(2):  # tendons du cou
            c.tube("torse", [(k * (0.5 + j * 0.7), -12.6, -1.2 + j * 1.3), (k * (0.7 + j * 0.3), -14.6, -0.8 + j), (k * 0.9, -16.3, -0.6 + j)], [0.3, 0.24, 0.26], P, 6, 3)
    c.tube("torse", [(0, -12.8, 0.1), (0, -14.6, 0), (0, -17, -0.4)], [(1.2, 1.1), (0.95, 0.95), (1.2, 1.2)], P, 12, 4, relief=0.15)
    # Crâne étiré, orbites béantes
    orbites = [((k * 1.35, -5.3, -4.0), 0.98, -1.7) for k in (-1, 1)]
    visage = orbites + [((k * 1.5, -6.6, -3.8), 0.95, 0.5) for k in (-1, 1)] + [((k * 2.3, -3.9, -2.9), 1.0, 0.6) for k in (-1, 1)] \
        + [((k * 2.6, -2.4, -2.0), 1.2, -0.65) for k in (-1, 1)] + [((0, -4.3, -4.4), 0.6, 0.28), ((0, -3.6, -4.4), 0.42, -0.5)] \
        + [((k * 2.9, -7.6, -0.8), 1.4, -0.45) for k in (-1, 1)] + [((0, -8.6, -2.6), 2.2, 0.35)]
    noir = [((k * 1.35, -5.2, -3.2), 1.15, (3, 2, 3), 1.0) for k in (-1, 1)]
    cernes = [((k * 1.35, -5.0, -3.5), 1.75, (42, 26, 36), 0.75) for k in (-1, 1)]
    coulures = [((k * 1.5 + d, -3.9 + j * 0.42, -4.0), 0.26, (26, 6, 10), 0.85) for k in (-1, 1) for d in (-0.45, 0.25) for j in range(5)]
    c.boule("tete", (0, -5.3, -0.5), (3.0, 4.7, 3.6), peau_livide, 52, 40, visage, 0.16, 0.9, plancher=-2.0, finesse=2.6,
            taches=cernes + noir + coulures + [((0, -3.5, -4.0), 0.4, (16, 8, 10), 0.95), ((0, -1.8, -1.0), 2.7, (34, 4, 8), 1.0)])
    yeux(c, 1.35, -5.25, -2.95, 0.22, oeil_blanc)
    c.dents("tete", -2.0, -0.6, 1.9, 2.75, 1, 1.15, 13, 1.25, 0.24)
    c.boule("machoire", (0, 0.75, -1.6), (1.95, 1.2, 2.8), peau_livide, 32, 18, [((0, 1.7, -4.0), 0.8, 0.55), ((1.3, 1.6, -2.6), 0.9, -0.3), ((-1.3, 1.6, -2.6), 0.9, -0.3)], 0.14, plafond=0.45, finesse=2.4,
            taches=[((0, 0.4, -1.5), 2.3, (40, 4, 8), 1.0)])
    c.dents("machoire", 0.5, -1.5, 1.6, 2.4, -1, 1.0, 11, 1.2, 0.22)
    for k in (-1, 1):  # lambeaux de joue tendus entre les mâchoires
        for j in range(3):
            c.tube("machoire", [(k * 2.0, -0.9, 0.4 - j * 0.75), (k * 1.75, 0.1, 0.0 - j * 0.8), (k * 1.95, 1.0, -0.1 - j * 0.8)], [0.24, 0.09, 0.22], peau_livide, 6, 3)
    for i in range(46):  # quelques longs cheveux collés
        a = c.rng.uniform(-2.2, 2.2)
        c.meche("tete", (math.sin(a) * 2.2, -9.0 + abs(a) * 0.55, 0.4 + math.cos(a) * 1.7), (math.sin(a) * 0.7, 0.35, math.cos(a) * 0.6), c.rng.uniform(4, 9), 0.09, cheveu, 0.7, 0.12)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.2, 0), (1.15, 1.2, 1.15), P, 12, 9, relief=0.2)
        c.tube("bras_" + nom, [(0, -0.4, 0), (0, 3, 0.1), (0, 7, 0), (0, 11, 0)], [0.95, (0.8, 0.95), 0.58, 0.72], P, 11, 5, relief=0.2)
        c.boule("avant_bras_" + nom, (0, 0, 0.15), (0.78, 0.9, 0.9), P, 10, 8, relief=0.12)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 3, 0), (0, 7.5, 0), (0, 11.2, 0)], [0.7, (0.78, 0.88), 0.48, (0.42, 0.6)], P, 11, 5, relief=0.18)
        c.main("main_" + nom, k, 1.05, P, 4.6)
        c.tube("cuisse_" + nom, [(0, -0.8, 0), (0, 2.5, 0), (0, 6.5, 0), (0, 10, 0)], [(1.35, 1.5), (1.3, 1.5), 0.85, 0.9], P, 13, 5, relief=0.25)
        c.boule("tibia_" + nom, (0, 0, -0.3), (0.95, 1.05, 0.95), P, 10, 8, relief=0.15)
        c.tube("tibia_" + nom, [(0, 0, 0), (0, 2.8, 0.35), (0, 6.5, 0.1), (0, 9, 0)], [0.85, (0.85, 1.1), 0.55, 0.62], P, 11, 5, relief=0.2)
        c.tube("pied_" + nom, [(0, 0.1, 0.9), (0, 0.15, -0.4), (0, 0.45, -2.2), (0, 0.7, -3.4)], [(0.55, 0.7), (0.8, 0.85), (1.1, 0.5), (0.9, 0.25)], P, 10, 4, relief=0.1)
        for i in range(4):
            x = -0.8 + i * 0.53
            c.tube("pied_" + nom, [(x, 0.6, -3.0), (x * 1.15, 0.5, -4.0), (x * 1.25, 0.9, -4.9)], [0.27, 0.24, 0.03], griffe, 6, 2, partage="orteil")
    c.exporter()


# ---------------------------------------------------------------- Le Père Noël

def bourrelet(c, os, points, r, meches, mat=fourrure_blanche, rayon=None):
    """Boudin de fourrure hérissé de mèches."""
    c.tube(os, points, [r] * len(points), mat, 10, 4, relief=0.4, freq=1.5)
    pts = catmull(points, 8)
    centre = pts.mean(0)
    for _ in range(meches):
        p = pts[c.rng.integers(len(pts))]
        d = c.rng.normal(size=3) + (p - centre) * 0.25
        d /= np.linalg.norm(d)
        c.meche(os, p + d * r * 0.7, d, c.rng.uniform(0.7, 1.5), 0.14, meche_propre, 0.25, 0.3)


def anneau(rx, rz, y, n=12, cz=0.0, pente=0.0):
    return [(math.sin(2 * math.pi * i / n) * rx, y + math.cos(2 * math.pi * i / n) * pente, cz + math.cos(2 * math.pi * i / n) * rz) for i in range(n + 1)]


def papier(couleur, ruban=None):
    """Papier cadeau un peu froissé et passé, semé d'étoiles pâles."""
    def m(p, s, t):
        froisse = fbm(p, 0.9, 301, 3)
        c = uni(p, couleur) * (1 + 0.3 * froisse[..., None])
        if ruban is None:
            points = np.hypot((s * 12) % 1 - 0.5, (t * 9) % 1 - 0.5)
            c = meler(c, np.minimum(255, np.asarray(couleur) * 0.5 + 120), rampe(0.24, 0.16, points) * 0.55)
        return meler(c, (40, 26, 20), rampe(0.15, 0.6, fbm(p, 0.5, 305, 4)) * 0.45), froisse * 0.5
    return m


def orge(p, s, t):
    raie = np.sin((t * 9 + s) * 2 * np.pi)
    return meler(uni(p, (222, 212, 200)), (168, 20, 28), rampe(-0.1, 0.1, raie)), s * 0


def paquet(c, centre, taille, tour, couleur, ruban, os="torse"):
    """Cadeau enrubanné : {taille} = largeur, hauteur, profondeur ; {tour} = angles autour de x, y et z."""
    (cx, sx), (cy, sy), (cz, sz) = ((math.cos(a), math.sin(a)) for a in tour)
    T = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    centre = np.asarray(centre, float)
    l, h, p = taille

    def bloc(l, h, p, mat):
        contour = np.array([(0.5, 0.42), (0.5, -0.42), (0.42, -0.5), (-0.42, -0.5), (-0.5, -0.42), (-0.5, 0.42), (-0.42, 0.5), (0.42, 0.5), (0.5, 0.42)])
        P, N = [], []
        for y, k, n in ((0.5, 0, 1), (0.5, 0.94, 1), (0.47, 1, 0), (-0.47, 1, 0), (-0.5, 0.94, -1), (-0.5, 0, -1)):
            P.append(np.column_stack([contour[:, 0] * l * k, np.full(9, y * h), contour[:, 1] * p * k]))
            plat = np.sign(np.round(contour, 1) * (np.abs(contour) > 0.45))
            N.append(np.column_stack([plat[:, 0], np.zeros(9), plat[:, 1]]) if n == 0 else np.tile([0.0, n, 0.0], (9, 1)))
        P, N = np.array(P) @ T.T + centre, np.array(N) @ T.T
        c.surface(os, P, np.broadcast_to(centre, P.shape), mat, finesse=1.2)
        c.surfaces[-1]["N"] = N / np.maximum(np.linalg.norm(N, axis=-1, keepdims=True), 1e-9)

    lien = papier(ruban, True)
    bloc(l, h, p, papier(couleur))
    bloc(l * 0.2, h + 0.16, p + 0.16, lien)
    bloc(l + 0.16, h + 0.16, p * 0.2, lien)
    e = l * 0.2
    for k in (-1, 1):
        boucle = np.array([(0, 0, 0), (k * 1.3, -1.5, -0.3), (k * 2.5, -1.2, 0), (k * 1.7, -0.2, 0.3), (0, 0, 0)]) * e + [0, -h / 2 - 0.1, 0]
        c.tube(os, [centre + T @ b for b in boucle], [(0.55 * e, 0.12)] * 5, lien, 7, 4)
    c.boule(os, centre + T @ np.array([0, -h / 2 - 0.35 * e, 0]), (0.5 * e,) * 3, lien, 9, 7)


def tete_noel(c, oeil, pupille, barbe=1):
    """Visage, barbe et bonnet, communs au père Noël et au géant de la forêt."""
    orbites = [((k * 1.75, -6.0, -5.0), 1.1, -1.75) for k in (-1, 1)]
    visage = orbites + [((k * 1.7, -7.4, -4.8), 1.15, 0.85) for k in (-1, 1)] + [((k * 2.7, -4.6, -4.2), 1.35, 0.85) for k in (-1, 1)] \
        + [((0, -4.9, -5.4), 0.95, 1.35), ((0, -4.4, -5.9), 0.7, 0.75), ((0, -6.8, -5.0), 0.5, -0.35)] \
        + [((k * 0.75, -4.4, -5.4), 0.55, 0.45) for k in (-1, 1)] + [((k * 0.9, -5.6, -4.8), 0.5, -0.25) for k in (-1, 1)]
    noir = [((k * 1.75, -6.0, -3.9), 1.25, (5, 2, 2), 1.0) for k in (-1, 1)]
    cernes = [((k * 1.75, -5.7, -4.3), 2.0, (70, 18, 22), 0.7) for k in (-1, 1)]
    nez = [((0, -4.5, -6.6), 1.35, (150, 34, 30), 0.65)] + [((k * 0.55, -3.9, -6.4), 0.3, (12, 2, 2), 1.0) for k in (-1, 1)]
    larmes = [((k * 1.8 + d, -4.7 + j * 0.45, -5.2), 0.28, (62, 4, 8), 0.9) for k in (-1, 1) for d in (-0.4, 0.35) for j in range(5)]
    c.boule("tete", (0, -5.4, -0.6), (4.3, 4.9, 4.5), peau_humaine, 56, 42, visage, 0.22, 0.9, plancher=-2.2, finesse=2.3,
            taches=cernes + noir + nez + larmes + [((0, -2.0, -1.5), 3.6, (44, 4, 8), 1.0)])
    yeux(c, 1.75, -5.95, -4.05, pupille, oeil)
    for k in (-1, 1):
        c.boule("tete", (k * 4.4, -5.2, 0.1), (0.5, 1.3, 0.9), peau_humaine, 12, 9, [((k * 5.0, -5.2, -0.2), 0.6, -0.4)], 0.12)
    c.dents("tete", -2.2, -0.6, 2.9, 4.0, 1, 1.9, 13, 1.2, 0.4)
    c.boule("machoire", (0, 1.0, -2.0), (3.2, 2.3, 4.2), peau_humaine, 34, 20, (), 0.2, plafond=0.35, finesse=1.8, taches=[((0, 0.3, -1.8), 3.5, (52, 5, 10), 1.0)])
    c.dents("machoire", 0.4, -1.9, 2.6, 3.7, -1, 1.7, 11, 1.2, 0.38)
    c.tube("machoire", [(0, 0.6, 0.6), (0, 0.0, -2), (0.2, 0.2, -4.4), (0.3, 0.9, -6.2)], [(1.1, 0.5), (1.2, 0.5), (0.95, 0.4), (0.3, 0.2)], langue, 10, 4, relief=0.1, finesse=1.4)
    for _ in range(230):  # barbe
        a = c.rng.uniform(-1.95, 1.95)
        e = c.rng.uniform(0.86, 1.02)
        y = c.rng.uniform(0.7, 2.9)
        f = 1 - 0.1 * max(0, y - 1.2)
        c.meche("machoire", (math.sin(a) * 3.2 * e * f, y, -2.0 - math.cos(a) * 4.0 * e * f), (math.sin(a) * 0.55, 0.9, -math.cos(a) * 0.6),
                barbe * c.rng.uniform(4.5, 8.8) * (1 - 0.2 * abs(a) / 2), c.rng.uniform(0.16, 0.34), meche_blanche, 0.55, 0.22)
    for _ in range(90):  # moustache et favoris
        k = c.rng.choice((-1, 1))
        a = c.rng.uniform(0.05, 1.75)
        c.meche("tete", (k * math.sin(a) * 3.5, -3.1 + c.rng.uniform(-0.35, 0.45), -0.8 - math.cos(a) * 4.45), (k * (0.9 if a < 1 else 0.25), 0.35 + a * 0.3, -0.35 * math.cos(a)),
                c.rng.uniform(2.2, 3.9), 0.22, meche_propre, 0.3, 0.2)
    for _ in range(44):  # sourcils
        k = c.rng.choice((-1, 1))
        q = c.rng.uniform(0, 1)
        c.meche("tete", (k * (0.75 + q * 2.3), -7.0 - q * 0.75, -5.2 + q * 1.2), (k * 0.9, -0.35, -0.55), c.rng.uniform(1.0, 2.0), 0.17, meche_propre, 0.12, 0.2)
    # Bonnet affaissé
    c.tube("tete", [(0, -8.2, -0.5), (0, -10.6, -0.2), (0.9, -13.2, 0.9), (3.1, -14.4, 2.8), (5.2, -12.6, 4.2), (6.0, -9.8, 4.6)],
           [(4.55, 4.7), (4.2, 4.2), (3.0, 3.0), (1.9, 1.9), (1.2, 1.2), 0.5], feutre, 20, 6, relief=0.5, freq=0.45)
    bourrelet(c, "tete", anneau(4.6, 4.8, -8.5, 14, -0.5, 0.5), 1.0, 90)
    c.boule("tete", (6.1, -9.0, 4.7), (1.35,) * 3, fourrure_blanche, 12, 10, relief=0.4, freq=1.5)
    for _ in range(40):
        d = c.rng.normal(size=3)
        d /= np.linalg.norm(d)
        c.meche("tete", np.array([6.1, -9.0, 4.7]) + d, d, 1.1, 0.13, meche_propre, 0.2, 0.3)


def pere_noel():
    c = Creature("pere_noel", 24)
    squelette(c, 8, 18, (0, -17.2, -2.2), (7.0, -14.6, 0.3), 9.5, 9, 3.4, 7.5, 6.7, (0, -2.6, 0.6))
    # Manteau : pans évasés, ventre lourd, épaules massives
    c.tube("bassin", [(0, -2.5, -0.4), (0, 0, -0.3), (0, 2.4, -0.1), (0, 4.2, 0)], [(7.0, 6.0), (6.9, 5.8), (7.0, 5.7), (7.2, 5.8)], feutre, 26, 5, relief=0.7, freq=0.35)
    c.boule("bassin", (0, 2.6, 0), (6.4, 2.6, 5.1), cuir, 16, 8)
    c.tube("torse", [(0, 1.4, -0.3), (0, -2.5, -0.9), (0, -6, -0.9), (0, -10, 0), (0, -13.5, 0.4), (0, -16.2, 0.2), (0, -17.6, 0)],
           [(6.7, 5.7), (7.5, 6.9), (7.3, 6.6), (6.9, 5.4), (6.8, 4.7), (4.0, 3.4), (2.4, 2.4)], feutre, 30, 6, relief=0.6, freq=0.35)
    bourrelet(c, "bassin", anneau(7.2, 5.9, 4.2), 0.85, 70)
    bourrelet(c, "torse", [(0, 0.6, -6.6), (0.1, -3, -8.0), (0, -6.5, -7.7), (-0.1, -10.5, -5.6), (0, -14.5, -4.3)], 0.62, 45)
    bourrelet(c, "torse", anneau(3.9, 3.6, -15.8, 12, -0.3, 0.7), 1.0, 60)
    # Ceinture et boucle
    c.tube("torse", anneau(7.55, 6.75, -1.0, 16, -0.75), [(0.32, 1.05)] * 17, cuir, 8, 3)
    for a, b in (((-1.7, -2.5), (1.7, -2.5)), ((1.7, -2.5), (1.7, 0.5)), ((1.7, 0.5), (-1.7, 0.5)), ((-1.7, 0.5), (-1.7, -2.5)), ((0, -1.0), (1.7, -1.0))):
        c.tube("torse", [(a[0], a[1], -8.0), ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, -8.05), (b[0], b[1], -8.0)], [0.34] * 3, laiton, 6, 2)
    # Hotte ouverte dans le dos, pleine à craquer de cadeaux
    bosses = [((4.8, -4, 12), 2.6, 1.3), ((-3, -8, 13), 2.4, 1.1), ((0.5, -2, 14), 2.6, 1.2), ((-5, -4, 10), 2.4, 1.0)]
    c.boule("torse", (0.6, -6.6, 8.9), (7.2, 7.6, 5.6), toile, 32, 22, bosses, 0.7, 0.4, plafond=-11.0)
    c.tube("torse", [(0.6, -10.0, 8.9), (0.6, -12.6, 8.9), (0.6, -14.6, 8.9)], [(6.4, 4.9), (5.7, 4.5), (6.5, 5.0)], toile, 32, 5, relief=0.45)
    c.boule("torse", (0.6, -13.4, 8.9), (5.8, 0.5, 4.5), cuir, 16, 5)
    bourrelet(c, "torse", [(x + 0.6, y, z) for x, y, z in anneau(6.5, 5.0, -14.6, 14, 8.9)], 0.75, 80)
    for k in (-1, 1):  # bretelles
        c.tube("torse", [(k * 3.6, -13.0, 5.2), (k * 4.4, -16.4, 2.4), (k * 4.6, -14.0, -4.0), (k * 5.2, -8.6, -6.6), (k * 6.9, -3.6, -3.4), (k * 6.2, -2.4, 4.6)], [(0.34, 0.8)] * 6, cuir, 8, 5)
    paquet(c, (-2.6, -16.4, 8.6), (4.6, 5.0, 4.4), (0.1, 0.4, -0.16), (150, 20, 26), (206, 160, 60))
    paquet(c, (3.2, -17.4, 9.2), (4.2, 6.6, 4.0), (-0.06, -0.3, 0.2), (24, 84, 44), (196, 30, 34))
    paquet(c, (0.2, -15.6, 11.6), (4.4, 3.8, 3.4), (-0.2, 0.15, 0.08), (32, 62, 128), (214, 214, 220))
    paquet(c, (0.5, -19.0, 7.6), (3.2, 3.2, 3.2), (0.12, 0.75, -0.1), (190, 142, 44), (150, 20, 26))
    paquet(c, (-5.6, -15.8, 10.6), (2.8, 3.4, 2.8), (0.0, 0.2, -0.34), (208, 204, 196), (24, 100, 52))
    for x, z, k in ((5.9, 10.8, 1), (-5.0, 6.4, -1)):  # sucres d'orge
        c.tube("torse", [(x, -13.0, z), (x + k * 0.5, -17.4, z), (x + k * 1.0, -20.6, z), (x + k * 2.2, -21.6, z), (x + k * 3.1, -20.4, z)], [0.5] * 5, orge, 9, 5, finesse=1.6)
    tete_noel(c, oeil_blanc, 0.25)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.3, 0), (2.7, 2.7, 2.8), feutre, 16, 12, relief=0.4, freq=0.5)
        c.tube("bras_" + nom, [(0, -0.6, 0), (0, 3, 0), (0, 6.5, 0), (0, 9.8, 0)], [2.5, (2.35, 2.5), 2.05, 2.1], feutre, 16, 5, relief=0.5, freq=0.45)
        c.boule("avant_bras_" + nom, (0, 0, 0.2), (2.15, 2.1, 2.2), feutre, 14, 10, relief=0.3)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 3, 0), (0, 7.0, 0)], [2.1, (2.05, 2.15), 1.85], feutre, 16, 5, relief=0.5, freq=0.5)
        bourrelet(c, "avant_bras_" + nom, anneau(1.75, 1.75, 7.0, 10), 0.75, 34)
        c.tube("avant_bras_" + nom, [(0, 6.4, 0), (0, 8, 0), (0, 9.6, 0)], [1.15, 1.0, 1.05], peau_humaine, 11, 4, relief=0.2)
        c.main("main_" + nom, k, 1.45, peau_humaine, 3.3)
        c.tube("cuisse_" + nom, [(0, -0.6, 0), (0, 3, 0), (0, 7.6, 0)], [(3.0, 3.2), (2.8, 2.9), 2.3], feutre, 16, 5, relief=0.5, freq=0.45)
        c.boule("tibia_" + nom, (0, 0, -0.1), (2.35, 2.2, 2.35), feutre, 14, 10, relief=0.3)
        bourrelet(c, "tibia_" + nom, anneau(2.0, 2.0, 1.4, 10), 0.7, 30)
        c.tube("tibia_" + nom, [(0, 0.8, 0), (0, 3.2, 0.1), (0, 6.6, 0.1)], [2.15, (1.95, 2.05), 1.75], cuir, 14, 5, relief=0.35, freq=0.8)
        c.tube("pied_" + nom, [(0, 0.2, 1.9), (0, -0.1, 0.4), (0, 0.2, -2.0), (0, 0.6, -4.0), (0, 0.9, -4.9)], [(1.3, 1.1), (1.8, 1.75), (2.0, 1.35), (1.75, 0.95), (0.5, 0.4)], cuir, 14, 5, relief=0.2)
        c.tube("pied_" + nom, [(0, 1.4, 2.0), (0, 1.45, -1.5), (0, 1.45, -4.6)], [(1.5, 0.35), (2.05, 0.35), (1.6, 0.35)], griffe, 10, 4)
    c.exporter()


def pere_noel_geant():
    """Celui qu'on aperçoit entre les arbres : démesuré, décharné, voûté sous sa hotte, avec deux braises pour yeux."""
    c = Creature("pere_noel_geant", 91)
    squelette(c, -6.8, 21, (0, -21.6, -2.4), (4.7, -19.2, 0.2), 15, 14.5, 2.5, 15, 14, (0, -2.6, 0.6))
    c.tube("bassin", [(0, -2.4, 0), (0, 0, 0), (0, 2.4, 0), (0, 5.4, 0.2)], [(3.4, 2.7), (3.9, 3.0), (4.2, 3.3), (4.7, 3.9)], feutre, 24, 5, relief=0.6, freq=0.4)
    c.boule("bassin", (0, 1.8, 0), (3.4, 2.0, 2.7), cuir, 14, 8)
    # Manteau trop grand qui flotte sur les côtes
    c.tube("torse", [(0, 1.2, 0), (0, -3.5, 0.2), (0, -8, 0.1), (0, -13, 0), (0, -17.5, 0.2), (0, -20.2, 0), (0, -21.8, -0.6)],
           [(3.7, 2.9), (2.9, 2.2), (3.7, 2.9), (4.6, 3.4), (4.6, 3.0), (2.4, 2.1), (1.3, 1.3)], feutre, 28, 7, relief=0.7, freq=0.4)
    bourrelet(c, "bassin", anneau(4.8, 4.0, 5.4), 0.7, 60)
    bourrelet(c, "torse", [(0, 0.8, -2.9), (0, -4, -2.3), (0.1, -9, -3.1), (0, -14, -3.5), (0, -18.6, -2.8)], 0.5, 45)
    bourrelet(c, "torse", anneau(2.7, 2.5, -19.8, 12, -0.3, 0.6), 0.85, 50)
    c.tube("torse", anneau(3.75, 2.95, -0.8, 16, 0.05), [(0.3, 0.8)] * 17, cuir, 8, 3)
    for a, b in (((-1.3, -2.0), (1.3, -2.0)), ((1.3, -2.0), (1.3, 0.4)), ((1.3, 0.4), (-1.3, 0.4)), ((-1.3, 0.4), (-1.3, -2.0))):
        c.tube("torse", [(a[0], a[1], -3.2), ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, -3.25), (b[0], b[1], -3.2)], [0.3] * 3, laiton, 6, 2)
    # Hotte plus grosse que lui
    bosses = [((6.5, -6, 13), 3.4, 1.7), ((-5, -12, 14), 3.2, 1.6), ((1, -4, 16), 3.4, 1.6), ((-6.5, -6, 11), 3.0, 1.4)]
    c.boule("torse", (0.4, -11, 10.6), (9.0, 11.0, 7.8), toile, 36, 26, bosses, 0.8, 0.35, plafond=-18.0)
    c.tube("torse", [(0.4, -17.0, 10.6), (0.4, -20.0, 10.6), (0.4, -22.6, 10.6)], [(8.0, 6.8), (7.2, 6.0), (8.2, 6.8)], toile, 36, 5, relief=0.5)
    c.boule("torse", (0.4, -21.0, 10.6), (7.3, 0.5, 6.0), cuir, 16, 5)
    bourrelet(c, "torse", [(x + 0.4, y, z) for x, y, z in anneau(8.2, 6.8, -22.6, 16, 10.6)], 0.85, 90)
    for k in (-1, 1):
        c.tube("torse", [(k * 3.4, -17.0, 5.0), (k * 3.6, -20.2, 1.8), (k * 3.4, -17.8, -3.2), (k * 3.5, -12.0, -3.9), (k * 4.2, -6.5, -1.6), (k * 4.6, -5.0, 4.4)], [(0.3, 0.7)] * 6, cuir, 8, 5)
    for centre, taille, tour, couleur, ruban in (((-3.6, -25.0, 9.6), (6.4, 6.8, 6.0), (0.1, 0.4, -0.16), (150, 20, 26), (206, 160, 60)),
                                                 ((4.4, -26.2, 10.8), (5.6, 9.2, 5.4), (-0.06, -0.3, 0.2), (24, 84, 44), (196, 30, 34)),
                                                 ((0.2, -24.0, 14.6), (6.2, 5.4, 4.6), (-0.2, 0.15, 0.08), (32, 62, 128), (214, 214, 220)),
                                                 ((0.8, -28.4, 8.6), (4.4, 4.4, 4.4), (0.12, 0.75, -0.1), (190, 142, 44), (150, 20, 26))):
        paquet(c, centre, taille, tour, couleur, ruban)
    tete_noel(c, oeil_braise, 0.45, 1.9)
    a, r = np.linspace(0, 2 * np.pi, 25)[None, :], np.linspace(0.02, 1, 8)[:, None] * 2.9
    for k in (-1, 1):  # halo : invisible sur la peau, additionné par la couche lumineuse
        centre = np.array([k * 1.75, -5.95, -5.6])
        disque = centre + np.stack([np.sin(a) * r, np.cos(a) * r, r * 0.12 * np.ones_like(a)], -1)
        c.surface("tete", disque, np.broadcast_to(centre + (0, 0, 1), disque.shape), halo, alpha=lambda p, s, t: s * 0 + 8)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.2, 0), (1.9, 1.9, 1.9), feutre, 16, 12, relief=0.35, freq=0.5)
        c.tube("bras_" + nom, [(0, -0.6, 0), (0, 5, 0), (0, 10, 0), (0, 15.3, 0)], [1.7, (1.35, 1.5), 1.15, 1.25], feutre, 15, 6, relief=0.5, freq=0.5)
        c.boule("avant_bras_" + nom, (0, 0, 0.2), (1.3, 1.35, 1.4), feutre, 12, 10, relief=0.3)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 4, 0), (0, 10.4, 0)], [1.25, (1.2, 1.3), 1.25], feutre, 15, 6, relief=0.5, freq=0.5)
        bourrelet(c, "avant_bras_" + nom, anneau(1.25, 1.25, 10.4, 10), 0.65, 32)
        c.tube("avant_bras_" + nom, [(0, 9.8, 0), (0, 12.4, 0), (0, 15.0, 0)], [0.72, 0.6, 0.68], peau_humaine, 11, 4, relief=0.2)
        c.main("main_" + nom, k, 1.35, peau_humaine, 5.6)
        c.tube("cuisse_" + nom, [(0, -0.8, 0), (0, 5, 0), (0, 10, 0), (0, 15.2, 0)], [(1.9, 2.1), (1.6, 1.8), 1.25, 1.3], feutre, 16, 6, relief=0.5, freq=0.45)
        c.boule("tibia_" + nom, (0, 0, -0.2), (1.4, 1.45, 1.5), feutre, 12, 10, relief=0.3)
        c.tube("tibia_" + nom, [(0, 0, 0), (0, 3, 0.1), (0, 6.4, 0.1)], [1.3, 1.25, 1.15], feutre, 14, 5, relief=0.4, freq=0.5)
        bourrelet(c, "tibia_" + nom, anneau(1.35, 1.35, 6.4, 10), 0.6, 28)
        c.tube("tibia_" + nom, [(0, 5.8, 0), (0, 9.5, 0.1), (0, 14, 0.1)], [1.35, 1.2, 1.3], cuir, 14, 5, relief=0.3, freq=0.8)
        c.tube("pied_" + nom, [(0, 0.2, 1.7), (0, -0.1, 0.4), (0, 0.2, -2.2), (0, 0.6, -4.8), (0, 0.9, -6.0)], [(1.1, 1.0), (1.5, 1.6), (1.7, 1.25), (1.45, 0.9), (0.4, 0.35)], cuir, 14, 5, relief=0.2)
        c.tube("pied_" + nom, [(0, 1.4, 1.8), (0, 1.45, -1.8), (0, 1.45, -5.6)], [(1.3, 0.35), (1.8, 0.35), (1.3, 0.35)], griffe, 10, 4)
    c.exporter()


# ---------------------------------------------------------------- Krampus

def pelage(c, os, axe, rayons, n, longueur, epaisseur=0.17):
    """Touffes plantées sur un tube imaginaire, couchées vers le bas."""
    A = catmull(axe, 6)
    R = catmull([(r, r) if np.isscalar(r) else r for r in rayons], 6)
    for _ in range(n):
        i = c.rng.integers(len(A))
        a = c.rng.uniform(0, 2 * math.pi)
        d = np.array([math.sin(a), 0, math.cos(a)])
        c.meche(os, A[i] + d * [R[i][0], 0, R[i][1]] * 0.92, d * 0.6 + [0, 0.8, 0], longueur * c.rng.uniform(0.6, 1.3), epaisseur * c.rng.uniform(0.7, 1.3), meche_noire, 0.35, 0.22)


def krampus():
    c = Creature("krampus", 66)
    squelette(c, 4, 15, (0, -15.6, -2.4), (5.3, -12.8, 0), 11, 10.5, 2.4, 9.5, 8.5, (0, -1.6, -1.4))
    F = poil
    tronc = [(0, 1, 0), (0, -3, 0.2), (0, -7, 0), (0, -11, 0.1), (0, -14, 0.3), (0, -15.4, -0.4)]
    ray = [(3.0, 2.4), (2.6, 1.9), (4.1, 3.0), (4.9, 3.3), (4.2, 2.8), (2.0, 2.0)]
    c.tube("torse", tronc, ray, F, 20, 6, relief=0.45)
    c.tube("bassin", [(0, -2, 0), (0, 0, 0), (0, 2.2, 0)], [(2.8, 2.2), (3.5, 2.6), (2.2, 1.9)], F, 16, 4, relief=0.4)
    cotes(c, peau_noire, 6, -12.6, 1.3, 4.65, 3.15, 0.42)
    for k in (-1, 1):  # pectoraux noueux
        c.boule("torse", (k * 2.0, -11.2, -2.6), (2.0, 1.5, 0.9), peau_noire, 14, 10, relief=0.25)
    c.tube("torse", [(0, -13.6, 0), (0, -15.6, -1.0), (0, -17.6, -2.2)], [(2.6, 2.6), (2.1, 2.3), (2.0, 2.2)], F, 14, 4, relief=0.4)
    pelage(c, "torse", [(0, -11, 0.3), (0, -13.4, 0.2), (0, -16.5, -1.4)], [(4.7, 3.2), (4.2, 3.0), (2.2, 2.4)], 210, 3.6, 0.2)
    pelage(c, "bassin", [(0, -2, 0), (0, 1.6, 0)], [(3.0, 2.3), (3.3, 2.5)], 90, 3.4, 0.19)
    # Tête de bouc décharnée
    orbites = [((k * 1.95, -5.0, -3.0), 0.95, -1.35) for k in (-1, 1)]
    visage = orbites + [((k * 1.8, -6.3, -3.2), 1.0, 0.9) for k in (-1, 1)] + [((k * 2.5, -3.6, -2.2), 1.2, 0.5) for k in (-1, 1)] \
        + [((0, -5.0, -3.8), 0.9, 0.4), ((0, -7.2, -2.6), 1.6, 0.35)]
    noir = [((k * 1.95, -5.0, -2.3), 1.05, (4, 2, 2), 1.0) for k in (-1, 1)]
    c.boule("tete", (0, -4.9, 0), (2.9, 3.5, 3.5), F, 44, 32, visage, 0.22, 0.9, plancher=-1.6, finesse=2.2,
            taches=noir + [((0, -1.2, 0), 2.6, (40, 4, 8), 1.0)])
    museau = [(0, -4.0, -1.4), (0, -3.7, -4.0), (0, -3.2, -6.6), (0, -2.9, -8.4), (0, -2.7, -9.1)]
    narines = [((k * 0.62, -3.3, -9.0), 0.42, (4, 1, 2), 1.0) for k in (-1, 1)]
    c.tube("tete", museau, [(2.3, 2.2), (1.85, 1.75), (1.5, 1.3), (1.35, 1.1), (0.45, 0.4)], peau_noire, 20, 7, relief=0.25, freq=0.9, finesse=2.0,
           taches=narines + [((0, -1.5, -6), 1.1, (52, 6, 10), 0.9)])
    for k in (-1, 1):  # babines retroussées, plis du museau
        c.tube("tete", [(k * 1.9, -2.1, -2.6), (k * 1.55, -2.25, -5.2), (k * 1.25, -2.2, -7.6), (k * 0.5, -2.2, -8.9)], [0.3, 0.36, 0.34, 0.2], chair, 7, 4, relief=0.08)
        for j in range(3):
            c.tube("tete", [(k * 0.3, -4.9 + j * 0.25, -4.4 - j * 1.1), (k * 1.2, -4.4 + j * 0.22, -4.3 - j * 1.1), (k * 1.6, -3.5 + j * 0.15, -4.4 - j * 1.1)], [0.13, 0.22, 0.12], peau_noire, 6, 3)
    yeux(c, 1.95, -5.0, -2.15, 0.36, oeil_rouge)
    c.dents("tete", -2.0, -2.2, 1.45, 6.4, 1, 1.45, 17, 1.35, 0.27)
    c.tube("machoire", [(0, 0.4, 1.8), (0, 0.6, -1.4), (0, 0.6, -4.4), (0, 0.4, -6.4), (0, 0.2, -7.0)], [(1.9, 0.9), (1.65, 0.75), (1.2, 0.6), (0.9, 0.5), (0.3, 0.25)], peau_noire, 16, 6, relief=0.2, finesse=1.6,
           taches=[((0, -0.3, z), 1.2, (56, 6, 10), 1.0) for z in (0, -2, -4, -5.5)])
    c.dents("machoire", 0.1, -0.7, 1.25, 5.7, -1, 1.2, 13, 1.3, 0.25)
    c.os("langue", "machoire", (0, -0.1, -3.6))
    c.tube("langue", [(0, 0, 2), (0, -0.35, -1), (0.15, 0.1, -3.6), (0.3, 1.8, -5.4), (0.2, 4.6, -5.9), (-0.2, 6.8, -5.4)], [(0.85, 0.35), (0.85, 0.35), (0.8, 0.32), (0.7, 0.3), (0.5, 0.24), 0.05], langue, 10, 5, relief=0.08, finesse=1.5)
    for _ in range(80):  # barbiche
        z = c.rng.uniform(-6.4, -2.0)
        c.meche("machoire", (c.rng.uniform(-0.8, 0.8), 0.9, z), (0, 1, -0.25), c.rng.uniform(2.5, 5.5) * (0.6 if z > -4 else 1), 0.17, meche_noire, 0.4, 0.2)
    for _ in range(150):  # crinière
        a = c.rng.uniform(-2.3, 2.3)
        y = c.rng.uniform(-8.0, -3.2)
        r = math.sqrt(max(0, 1 - ((y + 4.9) / 3.6) ** 2))
        c.meche("tete", (math.sin(a) * 2.8 * r, y, math.cos(a) * 3.3 * r), (math.sin(a) * 0.8, 0.35, math.cos(a) * 0.9 + 0.2), c.rng.uniform(2, 4.6), 0.19, meche_noire, 0.45, 0.25)
    for k in (-1, 1):
        # Cornes en spirale, annelées
        pts, r = [], []
        for i in range(12):
            t = i / 11
            a = -0.5 + t * 4.6
            e = 3.7 * (1 - 0.42 * t)
            pts.append((k * (1.5 + t * 6.4 + 0.6 * math.sin(a)), -9.6 - math.sin(a) * e * 0.9 - t * 1.2, 2.9 - math.cos(a) * e))
            r.append(1.3 * (1 - t) ** 0.72 + 0.04)
        c.tube("tete", [(k * 1.2, -7.0, -0.6)] + pts, [1.35] + r, corne, 14, 5, relief=0.12, freq=1.2, finesse=1.3)
        # Oreilles tombantes
        c.tube("tete", [(k * 2.5, -6.0, 0.4), (k * 4.2, -5.6, 0.7), (k * 5.8, -4.2, 0.9), (k * 6.6, -2.6, 0.9)], [(0.5, 0.4), (0.95, 0.3), (0.75, 0.22), 0.05], F, 10, 4, relief=0.08)
    # Cape en lambeaux, col de fourrure
    n, m = 27, 23
    U, V = np.meshgrid(np.linspace(-1, 1, n), np.linspace(0, 1, m))
    a = U * (1.75 - 0.35 * V)
    pli = np.sin(U * 17) * (0.15 + 0.75 * V) + np.sin(U * 9 + 1) * 0.5 * V
    X = np.sin(a) * (5.3 + 2.6 * V)
    Z = np.cos(a) * (3.4 + 2.8 * V) + pli + 0.5
    cape = np.dstack([X, V * 24.0, Z - 0.0])
    c.os("cape", "torse", (0, -13.6, 0.2))
    dechire = lambda p, s, t: np.where(t > 0.86 - 0.22 * bruit(np.stack([s * 15, s * 0, s * 0], -1), 5) + 0.1 * fbm(p, 0.8, 6), 0, np.where((fbm(p, 0.32, 8) > 0.44) & (t > 0.35), 0, 255))
    c.surface("cape", cape, cape * [0, 1, 0], feutre, boucle=False, alpha=dechire, finesse=0.9)
    bourrelet(c, "torse", [(math.sin(t) * 5.0, -13.9 + 0.5 * math.cos(t), 0.2 + math.cos(t) * 3.4) for t in np.linspace(-2.3, 2.3, 11)], 0.95, 90)
    # Chaînes croisées et grelots
    def maillon(os, p, d, tourne):
        d = np.asarray(d, float) / np.linalg.norm(d)
        s = np.cross(d, (0, 0, 1.0)) if abs(d[2]) < 0.9 else np.cross(d, (0, 1.0, 0))
        s /= np.linalg.norm(s)
        if tourne:
            s = np.cross(d, s)
        c.tube(os, [np.asarray(p) + d * math.cos(q) * 0.78 + s * math.sin(q) * 0.45 for q in np.linspace(0, 2 * math.pi, 9)], [0.15] * 9, fer, 5, 1, partage="maillon")
    trajet = catmull([(-4.6, -13.6, -1.6), (-1.8, -10.0, -4.0), (1.6, -6.0, -3.7), (3.8, -2.6, -2.0), (3.2, -1.6, 2.2), (-0.5, -5.0, 3.6), (-4.2, -10.5, 3.0), (-5.0, -13.6, 0.2)], 7)
    for i in range(len(trajet) - 1):
        maillon("torse", trajet[i], trajet[i + 1] - trajet[i], i % 2)
    for i in range(5):
        a = -0.9 + i * 0.45
        c.boule("bassin", (math.sin(a) * 3.7, -0.9 + 0.5 * math.cos(a * 2), -math.cos(a) * 2.9), (0.72,) * 3, laiton, 12, 9, partage="grelot", finesse=1.6)
    c.tube("bassin", anneau(3.45, 2.65, -1.5), [0.3] * 13, cuir, 7, 3)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.3, 0), (1.8, 2.0, 1.8), F, 14, 10, relief=0.35)
        c.tube("bras_" + nom, [(0, -0.4, 0), (0, 3, 0), (0, 7, 0), (0, 11, 0)], [1.6, (1.45, 1.7), 1.0, 1.05], F, 13, 5, relief=0.3)
        pelage(c, "bras_" + nom, [(0, 0, 0), (0, 5, 0), (0, 10, 0)], [1.7, 1.35, 1.0], 80, 2.6)
        c.boule("avant_bras_" + nom, (0, 0, 0.2), (1.1, 1.15, 1.2), F, 11, 8, relief=0.2)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 3, 0), (0, 7, 0), (0, 10.7, 0)], [1.0, (1.15, 1.3), 0.75, (0.65, 0.85)], F, 13, 5, relief=0.25)
        pelage(c, "avant_bras_" + nom, [(0, 0, 0), (0, 4, 0), (0, 8, 0)], [1.05, 1.2, 0.8], 80, 2.8)
        c.tube("avant_bras_" + nom, anneau(1.0, 1.1, 8.6, 10), [(0.28, 0.6)] * 11, fer, 7, 2)
        for i in range(5):
            maillon("avant_bras_" + nom, (k * 1.35, 9.2 + i * 1.05, 0.2), (0.05, 1, 0), i % 2)
        c.main("main_" + nom, k, 1.3, peau_noire, 4.4)
        # Pattes de bouc : cuisse puissante, canon fin, sabot fendu
        c.tube("cuisse_" + nom, [(0, -0.9, 0), (0, 2.4, 0.1), (0, 6, 0), (0, 9.5, 0)], [(2.1, 2.5), (2.05, 2.5), 1.35, 1.2], F, 15, 5, relief=0.4)
        pelage(c, "cuisse_" + nom, [(0, 0, 0), (0, 4, 0), (0, 9, 0)], [(2.1, 2.5), (1.8, 2.1), 1.2], 120, 3.0, 0.19)
        c.boule("tibia_" + nom, (0, 0, -0.2), (1.25, 1.3, 1.3), F, 11, 8, relief=0.2)
        c.tube("tibia_" + nom, [(0, 0, 0), (0, 2.6, 0.5), (0, 6, 0.2), (0, 8.6, 0)], [1.15, (1.05, 1.35), 0.68, 0.85], F, 13, 5, relief=0.25)
        pelage(c, "tibia_" + nom, [(0, 0, 0), (0, 4, 0.3), (0, 8.2, 0)], [1.2, 1.0, 0.9], 90, 2.6)
        for j in (-1, 1):
            c.tube("pied_" + nom, [(j * 0.45, -0.8, 0.5), (j * 0.62, 0.4, -0.2), (j * 0.72, 1.45, -1.0), (j * 0.7, 1.98, -1.4)], [(0.6, 0.95), (0.72, 1.3), (0.8, 1.75), (0.72, 1.6)], griffe, 11, 4, relief=0.06, finesse=1.4)
            c.boule("pied_" + nom, (j * 0.71, 1.95, -1.35), (0.72, 0.05, 1.6), griffe, 10, 4)
    c.exporter()


# ---------------------------------------------------------------- La Noyée du lac

def noyee():
    c = Creature("noyee", 57)
    squelette(c, 5, 13, (0, -13.6, -0.4), (3.5, -11.4, 0.2), 10.5, 10.5, 1.6, 9.5, 8.5, (0, -2.5, 0.9))
    P = peau_noyee
    c.tube("bassin", [(0, -2, 0), (0, 0, 0), (0, 1.6, 0)], [(2.2, 1.6), (2.8, 1.9), (1.6, 1.3)], P, 14, 4, relief=0.3)
    c.tube("torse", [(0, 0.6, 0), (0, -2.8, 0.3), (0, -6, 0.2), (0, -9.2, 0), (0, -11.6, 0.1), (0, -12.8, 0)],
           [(2.3, 1.6), (1.7, 1.15), (2.6, 1.9), (3.0, 2.1), (2.6, 1.5), (1.0, 0.9)], P, 18, 6, relief=0.3)
    cotes(c, P, 6, -10.8, 1.15, 3.1, 2.25, 0.3)
    # Chemise de nuit déchirée : lambeaux raides autour des hanches, haut plaqué sur les côtes
    c.tube("torse", [(0, 0.9, 0), (0, -2.8, 0.2), (0, -6, 0.1), (0, -8.6, 0)], [(3.0, 2.3), (2.35, 1.75), (3.0, 2.4), (3.35, 2.5)], linceul, 22, 6, relief=0.5, freq=0.5)
    c.tube("bassin", [(0, -3.4, 0.2), (0, 1.5, 0), (0, 4.6, 0.1)], [(2.5, 1.95), (3.5, 2.8), (3.9, 3.2)], linceul, 24, 5, relief=0.6, freq=0.45)
    for i in range(15):
        a = 2 * math.pi * i / 15 + c.rng.uniform(-0.12, 0.12)
        x, z, l = math.sin(a) * 3.75, math.cos(a) * 3.1, c.rng.uniform(3.0, 7.5)
        c.tube("bassin", [(x, 4.0, z), (x * 1.06, 4.4 + l * 0.5, z * 1.08), (x * 1.0 + c.rng.uniform(-0.5, 0.5), 4.6 + l, z * 1.1)], [(0.85, 0.22), (0.62, 0.16), (0.08, 0.05)], linceul, 7, 3)
    for k in (-1, 1):
        c.tube("torse", [(k * 0.4, -11.3, -1.5), (k * 2.0, -11.8, -1.4), (k * 3.6, -11.6, -0.2)], [0.26, 0.32, 0.36], P, 7, 3)
        c.tube("torse", [(k * 2.4, -8.4, -2.0), (k * 2.3, -10.4, -1.7), (k * 1.9, -12.0, -0.6), (k * 1.8, -11.0, 1.5)], [(0.55, 0.2)] * 4, linceul, 7, 3)
        for j in range(2):
            c.tube("torse", [(k * (0.5 + j * 0.5), -11.4, -1.1 + j * 1.2), (k * (0.6 + j * 0.3), -13.2, -0.7 + j * 0.9), (k * 0.8, -14.8, -0.4 + j * 0.8)], [0.26, 0.2, 0.22], P, 6, 3)
    c.tube("torse", [(0, -11.7, 0.1), (0, -13.3, 0), (0, -15.4, -0.2)], [(1.05, 1.0), (0.82, 0.85), (1.05, 1.05)], P, 12, 4, relief=0.15)
    # Éclats de glace qui percent le dos et les épaules
    for i in range(19):
        x, y = c.rng.uniform(-2.5, 2.5), c.rng.uniform(-12, -2.5)
        l = c.rng.uniform(1.8, 5.2) * (1.25 - abs(x) * 0.2)
        d = np.array([x * 0.22 + c.rng.uniform(-0.25, 0.25), c.rng.uniform(-0.95, -0.1), 1.0])
        d /= np.linalg.norm(d)
        p, r = np.array([x, y, 1.5]), c.rng.uniform(0.35, 0.72)
        c.tube("torse", [p, p + d * l * 0.55, p + d * l], [r, r * 0.7, 0.03], glace, 5, 2, finesse=1.3)
    # Visage : joues crevées, orbites creuses, yeux laiteux, bouche décrochée
    visage = [((k * 1.2, -4.9, -3.5), 0.95, -1.15) for k in (-1, 1)] + [((k * 1.3, -6.1, -3.3), 0.85, 0.45) for k in (-1, 1)] \
        + [((k * 2.0, -3.6, -2.5), 0.9, 0.55) for k in (-1, 1)] + [((k * 2.15, -2.2, -1.7), 1.1, -0.75) for k in (-1, 1)] \
        + [((0, -4.1, -3.9), 0.5, 0.5), ((0, -3.4, -3.9), 0.36, -0.35), ((0, -7.6, -2.3), 1.9, 0.3)] + [((k * 2.5, -6.8, -0.6), 1.2, -0.4) for k in (-1, 1)]
    cernes = [((k * 1.2, -4.7, -3.1), 1.45, (26, 24, 46), 0.85) for k in (-1, 1)]
    larmes = [((k * 1.25 + d, -3.7 + j * 0.4, -3.5), 0.24, (16, 20, 34), 0.8) for k in (-1, 1) for d in (-0.35, 0.2) for j in range(5)]
    c.boule("tete", (0, -4.9, -0.4), (2.6, 4.1, 3.15), P, 52, 40, visage, 0.14, 0.9, plancher=-1.9, finesse=2.6,
            taches=cernes + larmes + [((0, -1.7, -1.0), 2.3, (14, 14, 28), 1.0), ((0, -3.35, -3.5), 0.35, (14, 14, 26), 0.9)])
    for k in (-1, 1):
        c.boule("tete", (k * 1.2, -4.85, -2.5), (0.64,) * 3, oeil_givre, 12, 9, finesse=1.8)
    c.dents("tete", -1.9, -0.6, 1.6, 2.35, 1, 0.95, 15, 1.25, 0.17, mat=glace)
    c.boule("machoire", (0, 0.9, -1.4), (1.65, 1.25, 2.4), P, 32, 18, [((0, 1.8, -3.4), 0.7, 0.5), ((1.1, 1.6, -2.3), 0.8, -0.3), ((-1.1, 1.6, -2.3), 0.8, -0.3)], 0.14, plafond=0.5, finesse=2.4,
            taches=[((0, 0.5, -1.4), 2.0, (12, 14, 30), 1.0)])
    c.dents("machoire", 0.55, -1.3, 1.35, 2.05, -1, 0.9, 13, 1.2, 0.15, mat=glace)
    for k in (-1, 1):
        for j in range(4):
            c.tube("machoire", [(k * 1.75, -0.9, 0.4 - j * 0.55), (k * 1.5, 0.1, 0.1 - j * 0.6), (k * 1.65, 1.0, -0.1 - j * 0.6)], [0.22, 0.08, 0.2], P, 6, 3)
    # Longs cheveux trempés : ils partent de la raie, collent au crâne puis pendent droit ; quelques-uns barrent le visage
    for i in range(330):
        a = c.rng.uniform(-math.pi, math.pi)
        face = abs(a) > 2.0
        if face and c.rng.random() < 0.87:
            continue
        s, k, e = math.sin(a), math.cos(a), c.rng.uniform(1.0, 1.12)
        raie = c.rng.uniform(-2.4, 2.4)
        bas = c.rng.uniform(3, 12) if not face else c.rng.uniform(-2.5, 5)
        dx, dz = c.rng.uniform(-0.5, 0.5, 2)
        r = c.rng.uniform(0.15, 0.3) * (0.7 if face else 1)
        pts = [(0.12 * np.sign(s), -9.0 + 0.09 * raie ** 2, raie * 0.8 if not face else -1.9), (s * 1.9 * e, -8.2, k * 2.3 * e - 0.3), (s * 2.75 * e, -5.4, k * 3.35 * e - 0.35),
               (s * 2.75 * e, -1.5, k * 3.3 * e - 0.3), (s * 2.8 * e + dx * 0.5, (bas - 1.5) / 2, k * 3.1 * e + dz * 0.5), (s * 2.7 * e + dx, bas, k * 3.0 * e + dz)]
        c.tube("tete", pts, [r * 0.8, r, r, r * 0.9, r * 0.7, r * 0.12], cheveu_mouille, 3, 2, partage="cheveu%d" % (i % 6))
    c.boule("tete", (0, -5.6, 0.35), (2.75, 3.6, 2.85), cheveu_mouille, 24, 18, plancher=-3.4)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.2, 0), (0.95, 1.0, 0.95), P, 12, 9, relief=0.2)
        c.tube("bras_" + nom, [(0, -0.4, 0), (0, 3, 0.1), (0, 7, 0), (0, 10.5, 0)], [0.8, (0.66, 0.78), 0.48, 0.6], P, 11, 5, relief=0.2)
        c.boule("avant_bras_" + nom, (0, 0, 0.15), (0.66, 0.78, 0.78), P, 10, 8, relief=0.12)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 3, 0), (0, 7, 0), (0, 10.7, 0)], [0.6, (0.64, 0.74), 0.4, (0.36, 0.52)], P, 11, 5, relief=0.18)
        c.main("main_" + nom, k, 0.92, P, 4.9)
        for i in range(5):  # glaçons sous l'avant-bras
            y = 1.5 + i * 1.9
            c.tube("avant_bras_" + nom, [(0, y, 0.45), (k * 0.1, y + 0.5, 1.1), (k * 0.1, y + 0.9, 1.5 + c.rng.uniform(0, 0.9))], [0.26, 0.17, 0.02], glace, 5, 2)
        c.tube("cuisse_" + nom, [(0, -0.8, 0), (0, 2.5, 0), (0, 6, 0), (0, 9.5, 0)], [(1.2, 1.35), (1.1, 1.3), 0.74, 0.78], P, 13, 5, relief=0.25)
        c.boule("tibia_" + nom, (0, 0, -0.3), (0.82, 0.92, 0.84), P, 10, 8, relief=0.15)
        c.tube("tibia_" + nom, [(0, 0, 0), (0, 2.6, 0.35), (0, 6, 0.1), (0, 8.5, 0)], [0.74, (0.74, 0.96), 0.48, 0.54], P, 11, 5, relief=0.2)
        c.tube("pied_" + nom, [(0, 0.1, 0.8), (0, 0.15, -0.4), (0, 0.45, -2.0), (0, 0.7, -3.1)], [(0.5, 0.62), (0.7, 0.75), (0.95, 0.45), (0.8, 0.22)], P, 10, 4, relief=0.1)
        for i in range(4):
            x = -0.7 + i * 0.46
            c.tube("pied_" + nom, [(x, 0.6, -2.7), (x * 1.15, 0.55, -3.6), (x * 1.2, 0.85, -4.2)], [0.24, 0.2, 0.03], griffe, 6, 2, partage="orteil")
    c.exporter()


if __name__ == "__main__":
    guetteur()
    pere_noel()
    pere_noel_geant()
    krampus()
    noyee()
