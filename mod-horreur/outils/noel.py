"""Sculpte les rennes, les lutins, la mère Noël, les accessoires des animaux et monstres du jeu, et les décorations.

Usage : python3 outils/noel.py (nécessite numpy et Pillow). S'appuie sur creatures.py.
"""
import math
import struct

import numpy as np
from PIL import Image

import creatures as K
from creatures import (SORTIE, Creature, anneau, bourrelet, bruit, catmull, chair, cuir, dent, fbm, feutre, griffe, laiton,
                       langue, meche_noire, meche_propre, meler, oeil_blanc, oeil_rouge, peau_livide, quads, rampe, sang, squelette, uni, veines, yeux)


# ---------------------------------------------------------------- Matières

def matiere(base, grain=18, freq=1.0, graine=300, tache=None, etire=(1, 1, 1), relief=0.6):
    def m(p, s, t):
        n = fbm(p * np.asarray(etire, float), freq, graine, 4)
        c = uni(p, base) + n[..., None] * grain
        if tache is not None:
            c = meler(c, tache, rampe(0.0, 0.6, fbm(p, 0.35 * freq, graine + 9)) * 0.45)
        return c, n * relief
    m.__name__ = "m%d_%d_%d_%d" % (*base, graine)
    return m


def tissu(base, graine=310, sale=0.0):
    def m(p, s, t):
        trame = bruit(p * 7, graine) * 0.5 + bruit(p * 13, graine + 1) * 0.5
        plis = fbm(p, (0.5, 0.2, 0.5), graine + 2, 4)
        c = uni(p, base) * (1 + plis[..., None] * 0.4) + trame[..., None] * 12
        if sale:
            c = sang(meler(c, (34, 24, 18), rampe(-0.1, 0.5, fbm(p, 0.4, graine + 3)) * 0.7), p, graine + 4, sale)
        return c, plis * 1.4 + trame * 0.25
    return m


peau_douce = matiere((226, 172, 146), 14, 1.2, 320, (222, 128, 112), relief=0.25)
peau_agee = matiere((224, 176, 152), 20, 1.0, 322, (214, 126, 112), (0.6, 2.6, 0.6), 0.45)
vert = tissu((26, 92, 44))
rouge = tissu((164, 24, 30), 314)
blanc = tissu((226, 220, 208), 318)
vert_sale = tissu((30, 58, 34), 311, 0.12)
rouge_sale = tissu((96, 16, 18), 315, 0.12)
blanc_sale = tissu((168, 156, 136), 319, 0.2)
peluche = matiere((240, 238, 232), 34, 2.6, 330, relief=1.3)
pelage_renne = matiere((112, 82, 60), 34, 3.4, 340, (72, 52, 40), (1, 1, 0.35), 1.2)
pelage_clair = matiere((186, 168, 146), 34, 3.4, 342, (142, 120, 98), (1, 0.4, 1), 1.2)
bois_renne = matiere((132, 104, 78), 28, 2.0, 344, (82, 60, 44), (1, 0.4, 1), 0.9)
truffe = matiere((34, 26, 25), 14, 2.5, 346)
ecorce = matiere((92, 64, 42), 40, 2.2, 350, (54, 36, 24), (1.6, 0.35, 1.6), 1.6)
neige = matiere((236, 242, 250), 10, 1.4, 352, (208, 222, 240), relief=0.35)
charbon = matiere((26, 26, 30), 16, 2.0, 354)
carotte = matiere((226, 112, 28), 26, 2.6, 356, etire=(0.4, 0.4, 2), relief=0.6)
or_ = matiere((222, 168, 56), 34, 1.2, 358, relief=0.3)
bois_vernis = matiere((104, 58, 32), 26, 1.4, 360, (66, 34, 20), (0.35, 2.4, 2.4), 0.4)
mousse_verte = matiere((38, 84, 42), 40, 3.0, 362, (20, 52, 30), relief=1.4)


def meche_brune(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 371)
    return uni(p, (150, 126, 102)) + n[..., None] * 30 + t[..., None] * 40, n * 0.7


def meche_rousse(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 372)
    return uni(p, (150, 74, 30)) + n[..., None] * 34, n * 0.7


def iris(couleur):
    """Œil complet : blanc, iris et pupille, tournés vers l'avant."""
    def m(p, s, t):
        d = np.hypot((s - 0.5) * 2, t - 0.5)
        c = uni(p, (240, 236, 228))
        c = meler(c, couleur, 1 - rampe(0.155, 0.18, d))
        c = meler(c, (8, 6, 8), 1 - rampe(0.075, 0.095, d))
        reflet = np.hypot((s - 0.535) * 2, t - 0.45)
        return meler(c, (255, 255, 255), 1 - rampe(0.02, 0.04, reflet)), s * 0
    return m


oeil_sombre = matiere((14, 9, 8), 3, 1, 380)


def verre(couleur):
    """Boule de verre : reflets peints, pour briller même sans lumière dynamique."""
    def m(p, s, t):
        c = uni(p, couleur) * (0.62 + 0.5 * (1 - t))[..., None]
        for a, b, r, k in ((0.42, 0.3, 0.07, 0.95), (0.9, 0.35, 0.09, 0.6), (0.6, 0.72, 0.12, 0.25)):
            d = np.hypot((s - a) * 1.6, t - b) / r
            c = meler(c, (255, 250, 240), k * np.exp(-d * d))
        return c, s * 0
    return m


def papier(fond, motif, genre):
    def m(p, s, t):
        x, y = p[..., 0] + p[..., 2] * 1.0, p[..., 1]
        if genre == 0:    # flocons
            u, v = (x * 0.42) % 1 - 0.5, (y * 0.42) % 1 - 0.5
            a, r = np.arctan2(v, u), np.hypot(u, v)
            k = (r < 0.36) & (np.abs(np.sin(a * 3)) * r < 0.045)
        elif genre == 1:  # rayures
            k = ((x + y) * 0.32) % 1 < 0.35
        elif genre == 2:  # pois
            k = np.hypot((x * 0.5) % 1 - 0.5, (y * 0.5) % 1 - 0.5) < 0.2
        else:             # losanges
            k = np.abs((x * 0.36) % 1 - 0.5) + np.abs((y * 0.36) % 1 - 0.5) < 0.2
        c = meler(uni(p, fond), motif, k * 0.9)
        n = fbm(p, 0.7, 390, 3)
        return c * (1 + n[..., None] * 0.13), n * 0.5
    return m


def satin(couleur):
    def m(p, s, t):
        fil = np.sin(t * 60) * 0.5
        lustre = np.sin(s * np.pi * 2) * 0.16
        return uni(p, couleur) * (0.95 + lustre)[..., None] + fil[..., None] * 6, fil * 0.12
    return m


def aiguilles(p, s, t):
    n = bruit(np.stack([s * 40, t * 30, s * 0], -1), 400)
    x = np.abs(s - 0.5) * 2
    c = uni(p, (28, 74, 40)) + n[..., None] * 24 + (x * 22 + t * 26)[..., None]
    return meler(c, (82, 58, 38), (x < 0.05) * 0.8), n * 0.4


def rameau(p, s, t):
    """Silhouette d'une branche de sapin : aiguilles en épi de part et d'autre du rameau."""
    x = np.abs(s - 0.5) * 2
    largeur = np.minimum(1, t * 5) * (1 - t) ** 0.55 * 0.95 + 0.05
    epi = ((t * 26 - x * 5.0) % 1) < 0.62
    return np.where((x < 0.06) | ((x < largeur) & epi), 255, 0)


# ---------------------------------------------------------------- Rennes

def renne():
    c = Creature("renne", 9)
    c.os("corps", None, (0, 8, 0))
    c.os("cou", "corps", (0, -1.6, -8.2))
    c.os("tete", "cou", (0, -8.6, -5.2))
    c.os("queue", "corps", (0, -2.6, 10.2))
    F, C = pelage_renne, pelage_clair
    c.tube("corps", [(0, 0.2, -10), (0, 0.4, -7), (0, 0.8, -2), (0, 0.5, 4), (0, -0.2, 8), (0, -0.4, 10.8)],
           [(2.2, 2.6), (3.7, 5.0), (4.2, 5.2), (4.0, 4.7), (3.7, 4.4), (1.2, 1.6)], F, 22, 6, relief=0.35, taches=[((0, 6, z), 4.2, (184, 166, 142), 0.75) for z in (-6, -2, 2, 6)])
    c.tube("cou", [(0, 1.6, 1.6), (0, -2.0, -1.2), (0, -6.0, -3.6), (0, -9.4, -5.0)], [(3.1, 4.2), (2.6, 3.5), (2.0, 2.6), (1.7, 2.0)], C, 18, 5, relief=0.35)
    for _ in range(190):  # fanon et crinière
        t = c.rng.uniform(0, 1)
        k = c.rng.uniform(-1, 1)
        y, z = 2.5 - 10 * t, -2.6 - 3.8 * t
        c.meche("cou", (k * (2.5 - t), y, z + abs(k) * 1.6), (k * 0.5, 1, -0.5), c.rng.uniform(2.2, 4.4) * (1.15 - 0.5 * t), 0.2, meche_brune, 0.5, 0.2)
    yeuxx = [((k * 1.7, -1.5, -2.6), 0.75, -0.35) for k in (-1, 1)]
    c.tube("tete", [(0, -0.8, 1.8), (0, -0.9, -0.6), (0, -0.4, -3.4), (0, 0.5, -6.4), (0, 0.9, -8.2), (0, 1.0, -8.9)],
           [(1.4, 1.5), (2.0, 2.2), (1.75, 1.95), (1.25, 1.35), (1.2, 1.15), (0.5, 0.5)], F, 20, 6, relief=0.14, finesse=1.7,
           taches=[((0, 1.2, -8.6), 1.6, (52, 40, 36), 0.9), ((0, -0.2, -6), 1.7, (150, 126, 104), 0.5)] + [((k * 1.7, -1.4, -2.4), 1.0, (52, 38, 30), 0.7) for k in (-1, 1)])
    c.boule("tete", (0, 0.45, -8.7), (0.85, 0.62, 0.45), truffe, 12, 8, finesse=2)
    c.tube("tete", [(0, 1.9, -7.8), (0, 2.2, -5.5), (0, 2.0, -3)], [(0.7, 0.3), (0.9, 0.5), (0.9, 0.5)], F, 9, 3)
    for k in (-1, 1):
        c.boule("tete", (k * 1.62, -1.35, -2.5), (0.42, 0.5, 0.55), oeil_sombre, 10, 8, finesse=2.5)
        c.boule("tete", (k * 1.98, -1.6, -2.65), (0.09, 0.12, 0.12), K.meche_propre, 6, 4)
        c.tube("tete", [(k * 1.4, -2.0, 0.6), (k * 3.0, -2.7, 1.1), (k * 4.3, -2.9, 1.5)], [(0.4, 0.4), (0.4, 0.95), 0.06], C, 9, 4)
        # Bois : une perche qui s'arque vers l'arrière puis vers l'avant, et ses andouillers.
        perche = [(k * 0.9, -2.5, 0.2), (k * 2.6, -5.6, 2.4), (k * 5.4, -10.0, 4.6), (k * 7.4, -15.0, 3.6), (k * 6.8, -19.0, 0.4)]
        c.tube("tete", perche, [0.62, 0.55, 0.5, 0.4, 0.06], bois_renne, 8, 5, relief=0.08, finesse=1.3)
        for base, pointe in (((1.4, -3.4, 0.8), (1.2, -5.4, -4.4)), ((2.6, -5.6, 2.4), (3.6, -8.8, -2.6)), ((5.4, -10.0, 4.6), (6.4, -11.8, 8.2)),
                             ((6.9, -13.4, 4.1), (8.8, -17.2, 6.6)), ((7.3, -15.6, 3.2), (9.6, -19.4, 2.8)), ((7.1, -17.4, 1.8), (8.8, -21.2, -0.4))):
            m = [(base[i] + pointe[i]) / 2 + (0, 0.9, 0)[i] for i in range(3)]
            c.tube("tete", [(k * v[0], v[1], v[2]) for v in (base, m, pointe)], [0.42, 0.34, 0.05], bois_renne, 7, 3, finesse=1.2)
    c.tube("queue", [(0, 0, 0), (0, 1.4, 0.9), (0, 3.4, 0.9)], [(0.9, 0.7), (1.1, 0.8), 0.1], C, 10, 4, relief=0.2)
    for nom, x, z, arriere in (("avd", -2.3, -6.4, 0), ("avg", 2.3, -6.4, 0), ("ard", -2.3, 7.0, 1), ("arg", 2.3, 7.0, 1)):
        c.os("cuisse_" + nom, "corps", (x, 2, z))
        c.os("canon_" + nom, "cuisse_" + nom, (0, 6.4, 0))
        e = 1.35 if arriere else 1
        c.tube("cuisse_" + nom, [(0, -2.6, 0), (0, 0.6, 0.1), (0, 3.6, 0.2), (0, 6.6, 0)], [(1.5, 2.3 * e), (1.5, 2.0 * e), (1.0, 1.25), (0.78, 0.95)], F, 13, 5, relief=0.2)
        c.boule("canon_" + nom, (0, 0, 0), (0.82, 0.95, 0.95), F, 10, 7)
        c.tube("canon_" + nom, [(0, 0, 0), (0, 3, 0), (0, 5.2, 0), (0, 6.1, -0.2)], [0.75, (0.55, 0.62), (0.62, 0.7), (0.8, 0.9)], C, 10, 4, relief=0.08)
        for j in (-1, 1):
            c.tube("canon_" + nom, [(j * 0.4, 5.7, -0.1), (j * 0.5, 6.8, -0.6), (j * 0.55, 7.58, -0.9)], [(0.45, 0.7), (0.55, 1.0), (0.6, 1.25)], griffe, 9, 3)
            c.boule("canon_" + nom, (j * 0.55, 7.55, -0.9), (0.6, 0.05, 1.25), griffe, 8, 3)
    # Collier à grelots
    c.tube("cou", anneau(2.75, 3.45, -3.6, 14, -2.3, -2.0), [(0.6, 0.28)] * 15, rouge, 7, 3)
    for i in range(5):
        a = math.pi + (i - 2) * 0.42
        c.boule("cou", (math.sin(a) * 3.0, -2.9 - math.cos(a) * 2.0, -2.5 + math.cos(a) * 3.8), (0.62,) * 3, laiton, 10, 7, partage="grelot", finesse=1.4)
    c.exporter()


# ---------------------------------------------------------------- Lutins

def bonnet_pointu(c, mat, bord, y, rx, rz, hauteur, penche, pompon=laiton):
    c.tube("tete", [(0, y + 0.3, 0), (0, y - hauteur * 0.35, 0.2), (penche * 0.3, y - hauteur * 0.75, 0.8), (penche, y - hauteur, 2.0), (penche * 1.7, y - hauteur * 0.8, 3.2)],
           [(rx, rz), (rx * 0.8, rz * 0.8), (rx * 0.45, rz * 0.45), 0.55, 0.12], mat, 18, 6, relief=0.25)
    bourrelet(c, "tete", anneau(rx * 1.02, rz * 1.02, y, 12), 0.55, 26, bord)
    c.boule("tete", (penche * 1.72, y - hauteur * 0.72, 3.3), (0.6,) * 3, pompon, 10, 8)


def membres_lutin(c, haut, bas, peau, horreur):
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.tube("bras_" + nom, [(0, -0.5, 0), (0, 1.5, 0), (0, 3.6, 0)], [1.0, 0.9, 0.8], haut, 11, 4, relief=0.12)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 1.4, 0), (0, 2.7, 0)], [0.8, 0.85, 1.0], haut, 11, 4, relief=0.12)
        c.tube("avant_bras_" + nom, anneau(0.95, 0.95, 2.7, 10), [0.26] * 11, blanc_sale if horreur else peluche, 7, 2)
        c.tube("avant_bras_" + nom, [(0, 2.4, 0), (0, 3.4, 0)], [0.55, 0.5], peau, 9, 2)
        c.main("main_" + nom, k, 0.72 if horreur else 0.5, peau, 4.6 if horreur else 2.6, griffes=horreur)
        c.tube("cuisse_" + nom, [(0, -0.6, 0), (0, 1.6, 0), (0, 3.6, 0)], [1.25, 1.05, 0.85], bas, 12, 4, relief=0.12)
        c.tube("tibia_" + nom, [(0, -0.2, 0), (0, 1.6, 0), (0, 3.4, 0)], [0.85, 0.8, 0.75], blanc_sale if horreur else blanc, 11, 4)
        for j in range(3):  # chaussettes rayées
            c.tube("tibia_" + nom, anneau(0.8, 0.8, 0.5 + j * 0.95, 10), [(0.1, 0.24)] * 11, rouge_sale if horreur else rouge, 6, 2)
        c.tube("pied_" + nom, [(0, 0.2, 1.1), (0, 0.35, 0), (0, 0.55, -1.6), (0, 0.2, -2.9), (0, -0.9, -3.4), (0, -1.3, -2.8)],
               [(0.75, 0.6), (0.95, 0.85), (0.9, 0.65), (0.55, 0.45), 0.28, 0.1], haut, 11, 5, relief=0.06)
        c.boule("pied_" + nom, (0, -1.35, -2.7), (0.34,) * 3, laiton, 8, 6)


def lutin(horreur):
    c = Creature("lutin_horreur" if horreur else "lutin", 77)
    squelette(c, 16, 0, (0, -7, -0.2), (2.4, -5.8, 0), 3.4, 3.2, 1.15, 3.6, 3.2, (0, -1.0, 0.3))
    H, B, P = (vert_sale, rouge_sale, peau_livide) if horreur else (vert, rouge, peau_douce)
    c.tube("bassin", [(0, -1.2, 0), (0, 0, 0), (0, 1.4, 0)], [(2.1, 1.8), (2.3, 2.0), (1.6, 1.4)], B, 16, 4, relief=0.15)
    c.tube("torse", [(0, 1.7, 0), (0, 0.4, 0), (0, -2.4, -0.1), (0, -5.2, 0), (0, -6.6, 0)], [(2.9, 2.5), (2.4, 2.1), (2.25, 1.95), (2.3, 1.75), (1.0, 0.95)], H, 20, 6, relief=0.2, freq=0.8)
    c.tube("torse", anneau(2.5, 2.2, 0.0, 14), [(0.2, 0.5)] * 15, cuir, 7, 2)
    for a, b in (((-0.6, -0.6), (0.6, -0.6)), ((0.6, -0.6), (0.6, 0.6)), ((0.6, 0.6), (-0.6, 0.6)), ((-0.6, 0.6), (-0.6, -0.6))):
        c.tube("torse", [(a[0], a[1], -2.45), ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, -2.5), (b[0], b[1], -2.45)], [0.14] * 3, laiton, 6, 2)
    for i in range(7):  # collerette à pointes
        a = 2 * math.pi * i / 7
        c.tube("torse", [(math.sin(a) * 0.9, -6.5, math.cos(a) * 0.8), (math.sin(a) * 2.1, -6.0, math.cos(a) * 1.9), (math.sin(a) * 3.0, -4.7, math.cos(a) * 2.6)], [(0.75, 0.14), (0.85, 0.14), 0.05], B, 8, 3)
        c.boule("torse", (math.sin(a) * 3.0, -4.5, math.cos(a) * 2.6), (0.27,) * 3, laiton, 7, 5, partage="grelotin")
    for i in range(3):
        c.boule("torse", (0, -4.6 + i * 1.5, -2.0), (0.27, 0.27, 0.16), or_, 8, 6, partage="bouton")
    c.tube("torse", [(0, -6, 0), (0, -7.4, -0.1)], [0.8, 0.8], P, 10, 2)
    relief_yeux = [((k * 1.15, -3.4, -2.7), 0.75, -0.95 if horreur else -0.3) for k in (-1, 1)]
    joues = [((k * 1.7, -2.3, -2.1), 0.9, 0.35 if not horreur else -0.45) for k in (-1, 1)] + [((0, -2.7, -3.0), 0.5, 0.75), ((0, -2.4, -3.5), 0.4, 0.4)]
    noir = [((k * 1.15, -3.4, -2.2), 0.95, (6, 3, 4), 1.0) for k in (-1, 1)] + [((k * 1.2 + d, -2.5 + j * 0.35, -2.8), 0.2, (40, 4, 8), 0.9) for k in (-1, 1) for d in (-0.2, 0.25) for j in range(6)]
    rose = [((k * 1.75, -2.2, -2.5), 0.9, (232, 104, 96), 0.6) for k in (-1, 1)] + [((0, -2.4, -3.8), 0.6, (226, 110, 96), 0.5)]
    c.boule("tete", (0, -3.2, -0.1), (2.7, 3.0, 2.6), P, 44, 32, relief_yeux + joues, 0.08, 1.2, plancher=-1.1, finesse=2.6,
            taches=noir + [((0, -1.0, -0.8), 2.2, (40, 4, 8), 1)] if horreur else rose)
    for k in (-1, 1):
        c.tube("tete", [(k * 2.3, -3.2, 0.1), (k * 4.0, -3.9, 0.5), (k * 5.4, -5.2, 0.9)], [(0.45, 0.9), (0.35, 0.85), 0.05], P, 10, 4, finesse=1.4)
    if horreur:
        yeux(c, 1.15, -3.4, -2.05, 0.2, oeil_blanc)
        c.dents("tete", -1.1, -0.2, 1.75, 2.35, 1, 1.15, 13, 1.35, 0.2)
        c.boule("machoire", (0, 0.75, -1.0), (1.85, 1.35, 2.0), P, 28, 16, (), 0.1, plafond=0.25, finesse=2, taches=[((0, 0.2, -0.9), 1.9, (46, 4, 8), 1)])
        c.dents("machoire", 0.3, -0.9, 1.5, 1.75, -1, 1.0, 11, 1.3, 0.18)
        c.tube("machoire", [(0, 0.3, 0.6), (0.1, 0, -1.2), (0.4, 0.8, -2.9), (0.5, 2.8, -3.3)], [(0.6, 0.25), (0.6, 0.25), (0.45, 0.2), 0.05], langue, 8, 4)
    else:
        for k in (-1, 1):
            c.boule("tete", (k * 1.15, -3.4, -2.05), (0.62, 0.68, 0.5), iris((52, 128, 74)), 20, 14, finesse=3)
            c.tube("tete", [(k * 0.55, -4.45, -2.6), (k * 1.2, -4.75, -2.5), (k * 1.8, -4.4, -2.1)], [0.1, 0.17, 0.08], meche_rousse, 6, 3)
        c.boule("machoire", (0, 0.0, -0.8), (1.85, 1.1, 1.75), P, 26, 14, [((0, 0.6, -2.4), 0.7, 0.25)], 0.05, finesse=1.8)
        c.tube("tete", [(-1.2, -1.75, -2.35), (-0.6, -1.35, -2.75), (0, -1.22, -2.85), (0.6, -1.35, -2.75), (1.2, -1.75, -2.35)], [0.07, 0.13, 0.15, 0.13, 0.07], matiere((172, 58, 56), 10, 1, 382), 6, 3)
        for _ in range(60):
            a = c.rng.uniform(-2.6, 2.6)
            if abs(a) > 0.9:
                c.meche("tete", (math.sin(a) * 2.5, -4.4, -math.cos(a) * 2.35), (math.sin(a), 0.7, -math.cos(a)), c.rng.uniform(1.4, 2.4), 0.22, meche_rousse, 0.4, 0.25)
    bonnet_pointu(c, H, blanc_sale if horreur else peluche, -4.9, 2.7, 2.6, 5.6, 1.6)
    membres_lutin(c, H, B, P, horreur)
    c.exporter()


# ---------------------------------------------------------------- Mère Noël

def mere_noel(horreur):
    c = Creature("mere_noel_horreur" if horreur else "mere_noel", 51)
    squelette(c, 12, 0, (0, -12.0, -0.6), (3.8, -10.2, 0), 6.2, 5.8, 1.8, 5.2, 5.2, (0, -1.7, 0.4))
    R, W, P = (rouge_sale, blanc_sale, peau_livide) if horreur else (rouge, blanc, peau_agee)
    c.tube("bassin", [(0, -2.0, 0), (0, 1, 0), (0, 5, 0), (0, 9.6, 0)], [(4.2, 3.6), (4.9, 4.4), (5.8, 5.3), (6.9, 6.3)], R, 30, 6, relief=0.55, freq=0.45)
    bourrelet(c, "bassin", anneau(6.9, 6.3, 9.7, 14), 0.6, 40, W if horreur else peluche)
    c.boule("bassin", (0, 8.6, 0), (6.4, 0.5, 5.8), cuir, 14, 5)
    c.tube("torse", [(0, 0, 0), (0, -2.4, 0), (0, -6.5, -0.4), (0, -9.4, -0.1), (0, -11.2, 0)], [(4.3, 3.7), (4.0, 3.4), (4.3, 3.9), (3.9, 3.0), (1.5, 1.4)], R, 24, 6, relief=0.3)
    # Tablier brodé et châle
    n, m = 15, 13
    U, V = np.meshgrid(np.linspace(-0.85, 0.85, n), np.linspace(0, 1, m))
    ry = -2.2 + V * 10.6
    rx = np.interp(ry, [-2.2, 1, 5, 9.6], [4.35, 5.1, 6.0, 7.1])
    tab = np.dstack([np.sin(U) * rx, ry, -np.cos(U) * rx * 0.93 - 0.35 - 0.12 * np.sin(U * 14)])
    c.surface("bassin", tab, tab * [0, 1, 0], W, boucle=False, finesse=1.2)
    c.tube("torse", anneau(4.3, 3.75, -1.8, 16), [(0.25, 0.6)] * 17, W, 8, 2)
    for k in (-1, 1):
        c.tube("torse", [(k * 1.4, -11.2, 1.8), (k * 4.3, -9.8, 1.0), (k * 3.9, -7.6, -2.8), (k * 1.0, -5.4, -4.4), (k * 0.4, -2.8, -4.5)], [(1.0, 0.4), (1.7, 0.5), (1.5, 0.45), (0.9, 0.35), (1.3, 0.2)], W, 10, 5, relief=0.25, freq=1.2)
    c.boule("torse", (0, -5.8, -4.7), (0.6, 0.6, 0.3), or_, 10, 7)
    c.tube("torse", [(0, -10.8, 0), (0, -12.8, -0.4)], [1.25, 1.25], P, 12, 3)
    e = 1.0
    orb = [((k * 1.35, -4.6, -3.2), 0.85, -1.25 if horreur else -0.35) for k in (-1, 1)]
    vis = orb + [((k * 2.1, -3.1, -2.6), 1.1, 0.4 if not horreur else -0.6) for k in (-1, 1)] + [((0, -3.7, -3.6), 0.6, 0.7), ((0, -3.3, -4.0), 0.45, 0.4)]
    noir = [((k * 1.35, -4.6, -2.5), 1.05, (6, 3, 4), 1.0) for k in (-1, 1)] + [((k * 1.4 + d, -3.5 + j * 0.4, -3.4), 0.24, (52, 4, 8), 0.9) for k in (-1, 1) for d in (-0.3, 0.3) for j in range(6)]
    rose = [((k * 2.1, -3.0, -2.9), 1.0, (232, 108, 100), 0.5) for k in (-1, 1)]
    c.boule("tete", (0, -4.4, -0.2), (3.2, 3.7, 3.2), P, 50, 36, vis, 0.12, 1.1, plancher=-1.9, finesse=2.5, taches=noir + [((0, -1.8, -1.0), 2.7, (44, 4, 8), 1)] if horreur else rose)
    for k in (-1, 1):
        c.boule("tete", (k * 3.2, -4.3, 0.2), (0.4, 0.9, 0.6), P, 10, 8)
        # Lunettes rondes
        c.tube("tete", [(k * 1.4 + math.sin(a) * 0.98, -4.5 + math.cos(a) * 0.98, -3.65 + 0.12 * abs(math.sin(a))) for a in np.linspace(0, 2 * math.pi, 15)], [0.09] * 15, or_, 5, 2)
        c.tube("tete", [(k * 2.35, -4.6, -3.5), (k * 3.1, -4.7, -1.8), (k * 3.3, -4.6, 0.1)], [0.08] * 3, or_, 5, 2)
    c.tube("tete", [(-0.45, -4.6, -3.7), (0, -4.8, -3.85), (0.45, -4.6, -3.7)], [0.08] * 3, or_, 5, 2)
    if horreur:
        yeux(c, 1.35, -4.6, -2.55, 0.24, oeil_blanc)
        c.dents("tete", -1.9, -0.3, 2.1, 2.9, 1, 1.5, 15, 1.35, 0.26)
        c.boule("machoire", (0, 1.0, -1.4), (2.3, 1.8, 2.7), P, 32, 18, (), 0.14, plafond=0.3, finesse=1.9, taches=[((0, 0.3, -1.2), 2.5, (46, 4, 8), 1)])
        c.dents("machoire", 0.35, -1.3, 1.85, 2.35, -1, 1.35, 13, 1.3, 0.24)
        for k in (-1, 1):
            for j in range(3):
                c.tube("machoire", [(k * 2.3, -0.6, 0.2 - j * 0.7), (k * 2.0, 0.3, -0.2 - j * 0.7), (k * 2.15, 1.1, -0.3 - j * 0.7)], [0.22, 0.08, 0.2], P, 6, 3)
    else:
        for k in (-1, 1):
            c.boule("tete", (k * 1.35, -4.55, -2.65), (0.58, 0.6, 0.45), iris((72, 108, 150)), 20, 14, finesse=3)
        c.boule("machoire", (0, 0.1, -1.1), (2.3, 1.4, 2.3), P, 28, 16, [((0, 0.9, -3.2), 0.9, 0.3)], 0.08, finesse=1.7)
        c.tube("tete", [(-1.1, -2.35, -3.0), (-0.5, -2.0, -3.4), (0, -1.9, -3.5), (0.5, -2.0, -3.4), (1.1, -2.35, -3.0)], [0.08, 0.15, 0.18, 0.15, 0.08], matiere((178, 66, 66), 10, 1, 384), 6, 3)
    # Cheveux gris et chignon
    for _ in range(220 if horreur else 60):
        a = c.rng.uniform(-math.pi, math.pi)
        if abs(a) < (0.7 if horreur else 0.35):
            continue
        y = c.rng.uniform(-7.9, -5.6 if abs(a) < 1.4 else -3.4)
        r = math.sqrt(max(0.02, 1 - ((y + 4.4) / 3.75) ** 2))
        p = (math.sin(a) * 3.25 * r, y, -0.2 - math.cos(a) * 3.25 * r)
        if horreur:
            c.meche("tete", p, (math.sin(a), 0.2, -math.cos(a) * 0.6), c.rng.uniform(3, 9), 0.15, K.meche_blanche, 0.6, 0.4)
        else:
            c.meche("tete", p, (math.sin(a) * 0.1 - math.copysign(0.25, a), -0.45, 1.0), c.rng.uniform(1.0, 1.6), 0.22, meche_propre, 0.02, 0.1)
    c.boule("tete", (0, -5.1, 0.75), (3.42, 3.55, 3.3), meche_mat, 28, 20, relief=0.22, freq=1.6, plancher=-3.4)
    if not horreur:
        c.boule("tete", (0, -8.2, 1.6), (1.6, 1.4, 1.6), meche_mat, 16, 12, relief=0.25, freq=1.4)
        for i in range(3):
            c.boule("tete", (0.9 + (i % 2) * 0.4, -7.6 - (i > 0) * 0.4, 0.2 - i * 0.3), (0.3,) * 3, verre((190, 20, 30)), 9, 7, partage="houx")
        for k in (-1, 1):
            c.tube("tete", [(0.9, -7.7, 0.1), (0.9 + k * 0.8, -8.2, -0.3), (0.9 + k * 1.7, -8.2, 0)], [(0.1, 0.1), (0.5, 0.12), 0.04], mousse_verte, 7, 3)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.2, 0), (1.7, 1.7, 1.7), R, 14, 10, relief=0.2)
        c.tube("bras_" + nom, [(0, -0.4, 0), (0, 3, 0), (0, 6.4, 0)], [1.55, 1.4, 1.2], R, 13, 5, relief=0.2)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 2.6, 0), (0, 4.6, 0)], [1.2, 1.2, 1.1], R, 13, 4, relief=0.2)
        bourrelet(c, "avant_bras_" + nom, anneau(1.1, 1.1, 4.7, 9), 0.4, 14, W if horreur else peluche)
        c.tube("avant_bras_" + nom, [(0, 4.2, 0), (0, 6.0, 0)], [0.72, 0.62], P, 10, 3)
        c.main("main_" + nom, k, 1.0 if horreur else 0.72, P, 4.4 if horreur else 2.7, griffes=horreur)
        c.tube("cuisse_" + nom, [(0, 0, 0), (0, 5.2, 0)], [1.5, 1.1], W, 10, 3)
        c.tube("tibia_" + nom, [(0, 0, 0), (0, 5.2, 0)], [1.1, 0.85], W, 10, 3)
        c.tube("pied_" + nom, [(0, 0.4, 1.3), (0, 0.4, 0), (0, 0.9, -1.9), (0, 1.1, -3.0)], [(0.9, 0.9), (1.15, 1.1), (1.1, 0.7), (0.5, 0.45)], cuir, 11, 4)
    if horreur:  # rouleau à pâtisserie
        c.tube("main_droit", [(0.2, 3.4, -5.5), (0.2, 3.4, -5.0), (0.2, 3.4, 3.4), (0.2, 3.4, 3.9)], [0.3, 0.95, 0.95, 0.3], bois_vernis, 12, 3, taches=[((0.2, 3.4, -4), 2.6, (70, 6, 8), 0.9)])
        c.tube("main_droit", [(0.2, 3.4, -7.4), (0.2, 3.4, -5.2)], [0.42, 0.34], bois_vernis, 9, 2)
    c.exporter()


def meche_mat(p, s, t):
    n = fbm(p, (3.5, 0.9, 3.5), 392, 3)
    return uni(p, (184, 180, 174)) + n[..., None] * 46, n * 1.4


# ---------------------------------------------------------------- Mère Noël au quotidien

teint = matiere((240, 200, 178), 5, 0.9, 420, relief=0.04)
levres = matiere((196, 62, 70), 8, 1.2, 422, relief=0.05)
velours = matiere((158, 14, 26), 12, 0.7, 424, (112, 8, 18), (1, 0.3, 1), 0.35)


duvet = matiere((246, 243, 238), 13, 2.2, 429, relief=0.35)


def ourlet(c, os, points, r):
    """Boudin de fourrure rase, tout en rondeurs."""
    c.tube(os, points, [r] * len(points), duvet, 14, 6, relief=0.3, freq=1.5, finesse=1.3)


def boucle_doree(p, s, t):
    """Cheveux lissés mèche à mèche, d'un blond très clair, avec un reflet en travers."""
    n = bruit(np.stack([s * 34, t * 2.2, s * 0], -1), 426) * 0.6 + bruit(np.stack([s * 80, t * 4, s * 0], -1), 427) * 0.4
    c = uni(p, (214, 176, 122)) + n[..., None] * np.array([34, 34, 30])
    return meler(c, (255, 238, 200), np.exp(-((t - 0.35) / 0.12) ** 2) * (0.4 + 0.3 * n)), n * 0.5


def regard(couleur):
    """Œil en amande : paupières, cils et iris clair, peints sur un globe tourné vers l'avant."""
    def m(p, s, t):
        x = (s - 0.5) * 2
        d = np.hypot(x, t - 0.5)
        c = uni(p, (246, 243, 240))
        c = meler(c, tuple(v * 0.45 for v in couleur), 1 - rampe(0.185, 0.2, d))
        c = meler(c, couleur, 1 - rampe(0.15, 0.185, d))
        c = meler(c, tuple(min(255, v * 1.5 + 30) for v in couleur), np.exp(-(((t - 0.6) / 0.07) ** 2 + (x / 0.1) ** 2)) * 0.8)
        c = meler(c, (8, 6, 10), 1 - rampe(0.075, 0.09, d))
        c = meler(c, (255, 255, 255), 1 - rampe(0.028, 0.04, np.hypot(x - 0.06, t - 0.42)))
        haut, bas = 0.385 + 0.9 * x * x, 0.665 - 0.7 * x * x
        c = c * (1 - 0.35 * np.exp(-np.clip(t - haut, 0, 1) / 0.05))[..., None]
        peau, _ = teint(p, s, t)
        c = meler(c, meler(peau, (196, 128, 112), np.exp(-np.abs(t - haut + 0.1) / 0.05) * 0.5), 1 - rampe(-0.012, 0.0, t - haut))
        c = meler(c, peau, rampe(0.0, 0.012, t - bas))
        c = meler(c, (196, 120, 108), np.exp(-((t - bas) / 0.014) ** 2) * 0.6)
        return meler(c, (34, 18, 16), np.exp(-((t - haut + 0.008) / 0.022) ** 2) * 1.0), s * 0
    return m


def jupe(p, s, t):
    """Velours à godets, frise de flocons brodée d'or au-dessus de l'ourlet."""
    c, relief = velours(p, s, t)
    c = c * (0.82 + 0.3 * np.cos(s * 2 * np.pi * 14))[..., None]
    x, y = (s * 22) % 1 - 0.5, (t - 0.83) * 9
    a, d = np.arctan2(y, x), np.hypot(x, y)
    secteur = np.abs((a / (np.pi / 3)) % 1 - 0.5) * (np.pi / 3)
    bras, long_ = d * np.sin(np.pi / 6 - secteur), d * np.cos(np.pi / 6 - secteur)
    flocon = ((bras < 0.04) & (d < 0.4)) | ((np.abs(long_ - 0.23 - bras * 0.6) < 0.035) & (bras < 0.14))
    filet = (np.abs(t - 0.765) < 0.004) | (np.abs(t - 0.895) < 0.004)
    return meler(c, (232, 184, 84), (flocon | filet) * 0.92), relief


def mere_noel_douce():
    c = Creature("mere_noel", 51)
    squelette(c, 12, 0, (0, -11.6, -0.2), (3.3, -9.9, 0), 6.2, 5.8, 1.8, 5.2, 5.2, (0, -1.7, 0.4))
    # Robe : jupe évasée à godets, corsage ajusté
    a = np.linspace(0, 2 * np.pi, 113)
    rangs, centres = [], []
    for t in np.linspace(0, 1, 22):
        y = -1.6 + 12.9 * t
        r = np.interp(t, [0, 0.12, 0.35, 0.7, 1], [2.75, 3.5, 4.7, 5.9, 6.7]) * (1 + 0.07 * t * np.cos(a * 14))
        rangs.append(np.stack([np.sin(a) * r, y + 0 * a, np.cos(a) * r * 0.93], -1))
        centres.append(np.stack([0 * a, y + 0 * a, 0 * a], -1))
    c.surface("bassin", np.array(rangs), np.array(centres), jupe)
    ourlet(c, "bassin", anneau(6.75, 6.3, 11.2, 16), 0.62)
    c.boule("bassin", (0, 10.6, 0), (6.3, 0.4, 5.8), cuir, 14, 5)
    c.tube("torse", [(0, 0, 0), (0, -2.0, 0), (0, -4.6, -0.1), (0, -7.0, -0.25), (0, -9.2, 0), (0, -10.8, 0.1)],
           [(3.0, 2.7), (2.6, 2.25), (2.9, 2.45), (3.2, 2.75), (3.0, 2.2), (1.3, 1.25)], velours, 30, 6, relief=0.06)
    c.tube("torse", anneau(2.85, 2.5, -1.5, 18), [(0.22, 0.62)] * 19, cuir, 8, 2)
    for p, q in (((-0.8, -2.1), (0.8, -2.1)), ((0.8, -2.1), (0.8, -0.9)), ((0.8, -0.9), (-0.8, -0.9)), ((-0.8, -0.9), (-0.8, -2.1))):
        c.tube("torse", [(p[0], p[1], -2.7), ((p[0] + q[0]) / 2, (p[1] + q[1]) / 2, -2.8), (q[0], q[1], -2.7)], [0.17] * 3, or_, 8, 2)
    for i in range(3):
        c.boule("torse", (0, -3.2 - i * 1.25, -2.42 - i * 0.13), (0.24, 0.24, 0.16), or_, 10, 7, partage="bouton")
    # Pèlerine courte bordée de fourrure, fermée par une broche
    c.tube("torse", [(0, -11.0, 0.1), (0, -10.2, 0), (0, -9.0, -0.1), (0, -7.4, -0.15)], [(1.5, 1.45), (3.4, 2.4), (5.0, 3.1), (5.35, 3.45)], velours, 34, 5, relief=0.08)
    ourlet(c, "torse", anneau(5.3, 3.45, -7.3, 16, -0.15), 0.42)
    ourlet(c, "torse", anneau(1.65, 1.6, -10.9, 12, 0.0), 0.42)
    c.boule("torse", (0, -10.3, -2.25), (0.5, 0.5, 0.25), or_, 14, 9)
    c.boule("torse", (0, -10.3, -2.45), (0.3, 0.3, 0.2), verre((20, 120, 60)), 12, 8, finesse=1.6)
    c.tube("torse", [(0, -10.4, 0), (0, -12.4, -0.1)], [1.0, 0.98], teint, 16, 3)
    # Visage d'un seul tenant : pommettes, nez fin, menton
    forme = [((k * 1.12, -4.15, -2.7), 0.62, -0.26) for k in (-1, 1)] + [((k * 1.55, -3.0, -2.3), 0.85, 0.14) for k in (-1, 1)] \
        + [((k * 2.1, -1.5, -1.2), 1.6, -0.62) for k in (-1, 1)] + [((0, -4.0, -3.0), 0.42, 0.14), ((0, -3.25, -3.1), 0.36, 0.42), ((0, -0.95, -2.0), 0.75, 0.3)]
    fard = [((k * 1.65, -2.95, -2.3), 0.75, (232, 122, 112), 0.42) for k in (-1, 1)] + [((0, -3.15, -3.4), 0.35, (232, 146, 128), 0.35)] \
        + [((k * 0.17, -2.92, -3.15), 0.09, (150, 84, 72), 0.6) for k in (-1, 1)]
    c.boule("tete", (0, -4.0, -0.2), (2.7, 3.35, 2.75), teint, 72, 56, forme, finesse=2.8, taches=fard)
    for k in (-1, 1):
        c.boule("tete", (k * 1.12, -4.15, -2.17), (0.66, 0.6, 0.52), regard((58, 132, 150)), 32, 24, finesse=5)
        for i in range(5):  # cils
            u = 0.12 + i * 0.12
            c.tube("tete", [(k * (1.12 + u), -4.31 + u * u * 0.6, -2.66 + u * 0.28), (k * (1.2 + u * 1.25), -4.43 + u * u * 0.45, -2.82 + u * 0.3), (k * (1.27 + u * 1.45), -4.55 + u * u * 0.4, -2.84 + u * 0.32)],
                   [0.035, 0.028, 0.008], oeil_sombre, 4, 2, partage="cil")
        c.tube("tete", [(k * 0.55, -5.12, -2.85), (k * 1.15, -5.3, -2.65), (k * 1.8, -4.98, -2.22)], [(0.06, 0.09), (0.06, 0.11), (0.03, 0.04)], matiere((150, 108, 70), 16, 3, 428), 6, 4)
        c.boule("tete", (k * 2.68, -3.9, 0.1), (0.25, 0.7, 0.45), teint, 12, 10)
        c.boule("tete", (k * 2.82, -3.05, -0.05), (0.2,) * 3, verre((190, 20, 30)), 10, 8, partage="boucle")
    c.tube("tete", [(-0.68, -2.45, -2.46), (-0.28, -2.36, -2.7), (0, -2.3, -2.74), (0.28, -2.36, -2.7), (0.68, -2.45, -2.46)], [0.02, 0.085, 0.075, 0.085, 0.02], levres, 10, 5, finesse=1.5)
    c.tube("tete", [(-0.64, -2.43, -2.46), (-0.3, -2.2, -2.65), (0, -2.12, -2.69), (0.3, -2.2, -2.65), (0.64, -2.43, -2.46)], [0.02, 0.09, 0.115, 0.09, 0.02], levres, 10, 5, finesse=1.5)
    # Chevelure : une calotte, une raie de côté et de longues anglaises
    c.boule("tete", (0, -4.35, 0.45), (3.02, 3.4, 2.95), boucle_doree, 40, 26, relief=0.12, freq=1.2, plancher=-2.0)
    for i in range(26):
        k = -1 if i % 2 else 1
        u = (i // 2) / 12
        ang = 0.72 + u * 2.35
        x, z = math.sin(ang) * k, -math.cos(ang)
        r = 0.42 + 0.12 * math.sin(i * 2.3)
        bas = -0.2 + 1.5 * math.sin(u * math.pi * 0.5) + 0.35 * math.sin(i * 1.7)
        c.tube("tete", [(0.45, -7.0, -0.6 + u * 0.6), (x * 2.0, -6.5, z * 2.0 + 0.1), (x * 2.95, -4.9, z * 2.95 + 0.15), (x * 3.05, -2.9, z * 3.0 + 0.2),
                        (x * 2.7, -1.5, z * 2.75 + 0.25), (x * 3.1, bas - 0.5, z * 2.9 + 0.3), (x * 2.75, bas + 0.4, z * 2.7 + 0.3)],
               [0.3, (0.75, 0.3), (0.72, 0.36), (r + 0.12, 0.4), (r, 0.36), (r * 0.8, 0.32), 0.05], boucle_doree, 9, 5, partage="anglaise%d" % (i % 5), finesse=1.5)
    # Bonnet et brin de houx
    c.tube("tete", [(0, -5.9, 0.15), (0, -7.6, 0.3), (0.7, -9.2, 0.8), (2.2, -9.9, 1.6), (3.7, -8.9, 2.2), (4.2, -7.2, 2.3)],
           [(3.35, 3.3), (2.95, 2.9), (1.9, 1.9), (1.1, 1.1), 0.65, 0.3], velours, 24, 6, relief=0.12)
    ourlet(c, "tete", anneau(3.35, 3.3, -6.15, 16, 0.15), 0.55)
    c.boule("tete", (4.25, -6.7, 2.3), (0.85,) * 3, duvet, 16, 12, relief=0.2, freq=1.5)
    for i in range(3):
        c.boule("tete", (-2.15 + (i % 2) * 0.42, -6.3 - (i > 0) * 0.35, -3.0 + (i == 2) * 0.2), (0.27,) * 3, verre((200, 18, 30)), 10, 8, partage="houx")
    for k in (-1, 1):
        c.tube("tete", [(-2.0, -6.4, -2.95), (-2.0 + k * 0.75, -6.7, -2.98), (-2.0 + k * 1.5, -6.6, -2.65)], [(0.1, 0.1), (0.42, 0.1), 0.04], mousse_verte, 8, 4)
    for nom, k in (("droit", -1), ("gauche", 1)):
        c.boule("bras_" + nom, (0, 0.2, 0), (1.35, 1.4, 1.35), velours, 16, 12)
        c.tube("bras_" + nom, [(0, -0.4, 0), (0, 3, 0), (0, 6.4, 0)], [1.3, 1.1, 0.95], velours, 16, 5, relief=0.06)
        c.tube("avant_bras_" + nom, [(0, 0, 0), (0, 2.6, 0), (0, 4.7, 0)], [0.95, 0.95, 1.1], velours, 16, 4, relief=0.06)
        ourlet(c, "avant_bras_" + nom, anneau(0.95, 0.95, 4.7, 10), 0.42)
        c.tube("avant_bras_" + nom, [(0, 4.2, 0), (0, 6.0, 0)], [0.56, 0.5], teint, 10, 3)
        c.main("main_" + nom, k, 0.55, teint, 1.9, griffes=False)
        c.tube("cuisse_" + nom, [(0, 0, 0), (0, 5.2, 0)], [1.3, 0.95], blanc, 10, 3)
        c.tube("tibia_" + nom, [(0, 0, 0), (0, 5.2, 0)], [0.95, 0.75], blanc, 10, 3)
        c.tube("pied_" + nom, [(0, 0.4, 1.2), (0, 0.4, 0), (0, 0.9, -1.7), (0, 1.1, -2.7)], [(0.75, 0.8), (0.95, 1.0), (0.9, 0.65), (0.4, 0.4)], cuir, 11, 4)
    c.exporter()


# ---------------------------------------------------------------- Accessoires des animaux et monstres du jeu
# Unité : une tête de zombie, large de 8, dont le sommet est en y = 0.

class Petit(Creature):
    cote = 256


def accessoires():
    c = Petit("bonnet", 5)
    c.os("bonnet", None, (0, 0, 0))
    c.tube("bonnet", [(0, 0.6, 0), (0, -1.6, 0), (0.6, -4.0, 0.6), (2.6, -5.6, 1.6), (4.8, -4.6, 2.2), (5.6, -2.4, 2.4)], [(4.35, 4.35), (4.0, 4.0), (2.7, 2.7), (1.6, 1.6), 0.95, 0.4], rouge, 14, 3, relief=0.25)
    c.tube("bonnet", anneau(4.55, 4.55, 0.4, 12), [0.95] * 13, peluche, 8, 2, relief=0.3, freq=1.5)
    c.boule("bonnet", (5.7, -1.6, 2.5), (1.25,) * 3, peluche, 10, 8, relief=0.3, freq=1.5)
    c.exporter()
    c = Petit("bois", 6)
    c.os("bois", None, (0, 0, 0))
    for k in (-1, 1):
        c.tube("bois", [(k * 1.8, 0.6, 0), (k * 3.4, -2.6, 0.5), (k * 4.4, -6.0, 0.2), (k * 3.8, -8.6, -0.4)], [0.62, 0.55, 0.45, 0.08], bois_renne, 7, 3)
        for a, b in (((2.9, -1.6, 0.3), (5.6, -3.6, 0)), ((4.1, -4.4, 0.4), (6.6, -6.8, 0.2)), ((4.2, -5.0, 0.3), (2.6, -7.0, -0.6))):
            c.tube("bois", [(k * a[0], a[1], a[2]), (k * (a[0] + b[0]) / 2, (a[1] + b[1]) / 2 + 0.4, a[2]), (k * b[0], b[1], b[2])], [0.42, 0.35, 0.06], bois_renne, 6, 2)
    c.tube("bois", anneau(4.15, 4.15, 0.1, 12), [(0.2, 0.4)] * 13, rouge, 6, 2)
    c.exporter()
    c = Petit("echarpe", 7)
    c.os("echarpe", None, (0, 0, 0))
    c.tube("echarpe", anneau(4.5, 3.3, 0.4, 12), [(0.85, 1.05)] * 13, rouge, 9, 2, relief=0.3, freq=1.2)
    for x, l in ((1.7, 7.0), (2.9, 5.4)):
        c.tube("echarpe", [(x, 0.6, -3.4), (x + 0.2, l * 0.5, -3.5), (x + 0.3, l, -3.3)], [(0.95, 0.32)] * 3, rouge, 8, 4, relief=0.15)
        c.tube("echarpe", [(x + 0.3, l - 0.1, -3.3), (x + 0.3, l + 0.9, -3.3)], [(0.95, 0.24)] * 2, peluche, 8, 2)
    c.exporter()


# ---------------------------------------------------------------- Décorations à poser
# Même repère : sol en y = 24, le mur derrière est en z = 8.

AMPOULE = object()


class Decor(Creature):
    def __init__(self, nom, graine, cote=256):
        super().__init__(nom, graine)
        self.cote = cote
        self.ampoules = []
        self.tour, self.origine = np.eye(3), np.zeros(3)
        self.os("d", None, (0, 0, 0))

    def ampoule(self, centre, r, couleur, allonge=1.35):
        centre = np.asarray(centre, float)
        a = np.linspace(0, 2 * np.pi, 7)[None, :]
        b = np.linspace(0, np.pi, 5)[:, None]
        D = np.stack([np.sin(a) * np.sin(b), -np.cos(b) * np.ones_like(a), np.cos(a) * np.sin(b)], -1)
        self.ampoules.append((centre + D * [r, r * allonge, r], D, couleur))

    def exporter_decor(self):
        res, rects = 40.0, None
        while rects is None:
            res *= 0.95
            rects = self._placer(res)
        atlas = np.zeros((self.cote, self.cote, 4), np.uint8)
        for x, y, w, h, i in rects.values():
            atlas[y - K.MARGE:y + h + K.MARGE, x - K.MARGE:x + w + K.MARGE] = self._peindre(self.surfaces[i], w, h)
        (SORTIE / "textures/block").mkdir(exist_ok=True)
        Image.fromarray(atlas).save(SORTIE / f"textures/block/{self.nom}.png", optimize=True)
        sorties = []

        def ajouter(P, N, U, V, mat, double):
            a, b = P.shape[:2]
            P, N = P @ self.tour.T + self.origine, N @ self.tour.T
            P = P * [1 / 16, -1 / 16, 1 / 16] + [0.5, 1.5, 0.5]
            N = N * [1, -1, 1]
            ombre = 0.74 + 0.26 * N[..., 1] + 0.08 * np.abs(N[..., 2]) - 0.04 * np.abs(N[..., 0])
            if double:
                ombre = np.full(P.shape[:2], 0.9)
            S = np.dstack([P, U, V, np.clip(ombre, 0.45, 1)]).reshape(-1, 6)
            F = quads(np.arange(a * b).reshape(a, b))
            Q = S[F]                                        # (n, 4, 6)
            g = np.cross(Q[:, 2, :3] - Q[:, 0, :3], Q[:, 3, :3] - Q[:, 1, :3])
            garde = np.linalg.norm(g, axis=1) > 1e-7
            Q, g, F = Q[garde], g[garde], F[garde]
            envers = (g * N.reshape(-1, 3)[F].sum(1)).sum(1) < 0
            Q[envers] = Q[envers][:, ::-1]
            sorties.append((Q, mat))
            if double:
                sorties.append((Q[:, ::-1], mat))
        for i, s in enumerate(self.surfaces):
            x, y, w, h, _ = rects[s["partage"] or i]
            a, b = s["P"].shape[:2]
            V, U = np.meshgrid(np.linspace(0, 1, a), np.linspace(0, 1, b), indexing="ij")
            # Un léger retrait : pas de débordement sur la surface voisine.
            ajouter(s["P"], s["N"], (x + 0.3 + U * (w - 0.6)) / self.cote, (y + 0.3 + V * (h - 0.6)) / self.cote, 0, s["alpha"] is not None)
        for P, D, couleur in self.ampoules:
            a, b = P.shape[:2]
            V, U = np.meshgrid(np.linspace(0.1, 0.4, a), np.linspace(0.1, 0.4, b), indexing="ij")
            ajouter(P, D, U + 0.5 * (couleur % 2), V + 0.5 * (couleur // 2), 1, False)
        total = sum(len(q) for q, _ in sorties)
        f = bytearray(struct.pack(">i", total))
        for Q, mat in sorties:
            for q in Q:
                f += struct.pack(">b", mat) + q.astype(">f4").tobytes()
        (SORTIE / f"maillages/{self.nom}.bin").write_bytes(f)
        print(f"{self.nom} : {total} faces, {res:.1f} texels par unité")

    def branche(self, depart, angle, longueur, chute, largeur):
        """Deux nappes d'aiguilles croisées le long d'un rameau qui ploie."""
        d = np.array([math.sin(angle), 0, math.cos(angle)])
        cote = np.array([d[2], 0, -d[0]])
        t = np.linspace(0, 1, 4)[:, None]
        axe = np.asarray(depart, float) + d * longueur * t + np.array([0, 1.0, 0]) * chute * longueur * (t ** 1.6 * 1.1 - t * 0.35)
        for v in (cote * 0.96 + np.array([0, 0.28, 0]), cote * 0.45 - np.array([0, 0.75, 0])):
            u = np.linspace(-1, 1, 3)[None, :, None]
            P = axe[:, None] + v[None, None] * u * largeur + np.array([0, 0.16, 0]) * np.abs(u) * largeur
            self.surface("d", P, P + [0, 1, 0], aiguilles, 1.5, "rameau%d" % self.rng.integers(3), boucle=False, alpha=rameau)
        return axe


BOULES = [verre((196, 22, 30)), verre((222, 164, 44)), verre((34, 92, 178)), verre((206, 210, 220)), verre((30, 128, 62))]


def sapin(nom, hauteur, rayon, etages, cote, neigeux=0):
    c = Decor(nom, 31, cote)
    e = hauteur / 44
    sol = 24
    # Pied : bûche dans un seau d'osier
    c.tube("d", [(0, sol - 5.2 * e, 0), (0, sol - 2.6 * e, 0), (0, sol - 0.05, 0)], [3.7 * e, 3.3 * e, 2.8 * e], bois_vernis, 14, 3, relief=0.12)
    c.boule("d", (0, sol - 5.0 * e, 0), (3.5 * e, 0.5 * e, 3.5 * e), ecorce, 12, 5)
    c.tube("d", [(0, sol - 2, 0), (0, sol - hauteur * 0.5, 0), (0, sol - hauteur * 0.97, 0)], [1.25 * e, 0.85 * e, 0.15 * e], ecorce, 8, 4, relief=0.12)
    for i in range(etages):
        t = i / (etages - 1)
        y = sol - hauteur * (0.2 + 0.75 * t)
        r = rayon * ((1 - t) ** 0.85 * 0.93 + 0.1)
        n = max(4, round(11 * (1 - t) + 4))
        for j in range(n):
            a = 2 * math.pi * (j + (i % 2) * 0.5) / n + c.rng.uniform(-0.12, 0.12)
            l = r * c.rng.uniform(0.86, 1.08)
            axe = c.branche((0, y + c.rng.uniform(-0.6, 0.6) * e, 0), a, l, 0.36 - 0.5 * t ** 3, max(1.4 * e, l * 0.3))
            bout = axe[-1] * 0.25 + axe[-2] * 0.75
            tirage = c.rng.uniform()
            if tirage < 0.3 and t < 0.93:
                q = c.rng.integers(5)
                rb = c.rng.uniform(0.75, 1.05) * max(e, 0.55)
                c.boule("d", bout + [0, rb * 1.3, 0], (rb,) * 3, BOULES[q], 10, 8, partage="boule%d" % q)
                c.tube("d", [bout + [0, rb * 0.42, 0], bout + [0, 0, 0]], [rb * 0.22] * 2, or_, 5, 1, partage="attache")
            elif tirage < 0.72:
                c.ampoule(bout + [0, 0.35 * e, 0], 0.42 * max(e, 0.6), int(c.rng.integers(4)))
    # Guirlande dorée en spirale
    pts = []
    for i in range(80):
        t = i / 79
        a = t * 2 * math.pi * 5.2
        r = rayon * ((1 - t) ** 0.85 * 0.93 + 0.1) * (0.8 - 0.02 * math.cos(a * 4))
        pts.append((math.sin(a) * r, sol - hauteur * (0.2 + 0.73 * t) + r * 0.17 + 0.35 * e * math.cos(a * 4), math.cos(a) * r))
    c.tube("d", pts, [0.3 * max(e, 0.6)] * 80, or_, 5, 1, relief=0.1, freq=2)
    # Étoile
    ye = sol - hauteur * 1.0
    P = []
    for i in range(11):
        a = math.pi * i / 5
        r = (3.0 if i % 2 == 0 else 1.25) * max(e, 0.5)
        P.append((math.sin(a) * r, ye - math.cos(a) * r))
    for z in (-0.7 * max(e, 0.5), 0.7 * max(e, 0.5)):
        G = np.array([[(0, ye, z)] * 11, [(x, y, 0) for x, y in P]], float)
        c.surface("d", G, np.broadcast_to([0, ye, 0], G.shape), or_, 1.4, boucle=False)
        c.surfaces[-1]["N"] = np.broadcast_to(np.array([0, 0, math.copysign(1.0, z)]), G.shape).copy()
    c.exporter_decor()


def boite(c, cx, y0, cz, l, h, p, mat, arrondi=0.35, partage=None):
    """Boîte aux arêtes adoucies : profil carré arrondi, extrudé puis refermé."""
    contour = []
    for sx, sz, a0 in ((1, 1, 0), (1, -1, math.pi / 2), (-1, -1, math.pi), (-1, 1, 1.5 * math.pi)):
        for a in (0.0, math.pi / 4, math.pi / 2):
            contour.append((sx * (l / 2 - arrondi) + math.sin(a0 + a) * arrondi, sz * (p / 2 - arrondi) + math.cos(a0 + a) * arrondi))
    contour.append(contour[0])
    C = np.array(contour)
    rangs = []
    for y, k in ((0, 0), (0, 0.9), (arrondi, 1), (h - arrondi, 1), (h, 0.93), (h, 0)):
        rangs.append(np.column_stack([cx + C[:, 0] * k, np.full(len(C), y0 - y), cz + C[:, 1] * k]))
    P = np.array(rangs)
    c.surface("d", P, np.broadcast_to([cx, y0 - h / 2, cz], P.shape), mat, partage=partage)
    N = np.zeros_like(P)
    N[:2, :, 1], N[4:, :, 1] = 1, -1
    N[2:4] = np.dstack([C[:, 0] / l, C[:, 0] * 0, C[:, 1] / p])
    c.surfaces[-1]["N"] = N / np.maximum(np.linalg.norm(N, axis=-1, keepdims=True), 1e-9)


def noeud(c, x, y, z, e, mat):
    for k in (-1, 1):
        c.tube("d", [(x, y, z), (x + k * 1.6 * e, y - 1.5 * e, z - 0.3 * e), (x + k * 2.9 * e, y - 1.0 * e, z), (x + k * 2.0 * e, y - 0.2 * e, z + 0.3 * e), (x, y, z)], [(0.7 * e, 0.12)] * 5, mat, 6, 4)
        c.tube("d", [(x, y, z), (x + k * 1.3 * e, y - 0.3 * e, z - 1.4 * e), (x + k * 2.0 * e, y + 0.05 * e, z - 2.8 * e)], [(0.55 * e, 0.1)] * 3, mat, 6, 3)
    c.boule("d", (x, y - 0.35 * e, z), (0.65 * e, 0.55 * e, 0.65 * e), mat, 9, 7)


def cadeau(c, x, z, l, h, p, mat, ruban, y0=24):
    boite(c, x, y0, z, l, h, p, mat)
    boite(c, x, y0 - h + 1.5, z, l + 0.5, 1.7, p + 0.5, mat, 0.3)
    for a, b in ((1.4, p + 0.72), (l + 0.72, 1.4)):
        boite(c, x, y0 + 0.02, z, a, h + 0.32, b, ruban, 0.12)
    noeud(c, x, y0 - h - 0.3, z, min(l, p) / 7.5, ruban)


def decorations():
    sapin("sapin_noel", 44, 15.5, 17, 512)
    sapin("petit_sapin", 17, 6.2, 9, 256)
    styles = {"rouge": ((172, 22, 30), (240, 232, 218), 0, (226, 178, 70)), "vert": ((22, 92, 50), (226, 184, 82), 2, (190, 26, 34)),
              "bleu": ((28, 58, 120), (226, 234, 244), 0, (214, 218, 228)), "or": ((214, 168, 76), (168, 26, 32), 1, (168, 26, 32))}
    tailles = {"rouge": (11, 9, 11), "vert": (12.5, 6, 9.5), "bleu": (8, 12, 8), "or": (10, 7.5, 12)}
    for nom, (fond, motif, genre, ruban) in styles.items():
        c = Decor("cadeau_" + nom, 41, 512)
        l, h, p = tailles[nom]
        cadeau(c, 0, 0, l, h, p, papier(fond, motif, genre), satin(ruban))
        c.exporter_decor()
    c = Decor("pile_cadeaux", 43, 512)
    s = styles
    for x, z, y, l, h, p, n in ((-3.4, 2.6, 24, 8.4, 8, 8, "rouge"), (4.2, 3.2, 24, 7, 5.6, 8.6, "vert"), (2.6, -4.0, 24, 9, 5, 6, "bleu"), (-3.2, 2.4, 14.6, 5.6, 4.4, 5.6, "or"), (-4.4, -4.6, 24, 4.6, 4.2, 4.6, "vert")):
        cadeau(c, x, z, l, h, p, papier(s[n][0], s[n][1], s[n][2]), satin(s[n][3]), y)
    c.exporter_decor()

    # Guirlande électrique : le câble pend entre deux clous, d'un bord à l'autre du bloc.
    c = Decor("guirlande_lumineuse", 44)
    creux = lambda x: 11.5 + 3.4 * (1 - (x / 8) ** 2)
    c.tube("d", [(x, creux(x), 7.2 - 0.25 * math.sin(x * 1.9)) for x in np.linspace(-8, 8, 13)], [0.17] * 13, mousse_verte, 6, 2)
    c.tube("d", [(x, creux(x) + 0.12 * math.cos(x * 3), 7.2 + 0.2 * math.cos(x * 1.9)) for x in np.linspace(-8, 8, 13)], [0.13] * 13, mousse_verte, 5, 2)
    for i, x in enumerate(np.linspace(-7, 7, 8)):
        c.tube("d", [(x, creux(x) - 0.1, 7.1), (x, creux(x) + 0.75, 7.0)], [0.3, 0.34], mousse_verte, 7, 1, partage="douille")
        c.ampoule((x, creux(x) + 1.5, 7.0), 0.5, i % 4, 1.6)
    c.exporter_decor()

    # Guirlande de sapin : rameaux, boules, nœuds et petites lumières.
    c = Decor("guirlande_sapin", 45, 512)
    for x in np.linspace(-8, 8, 25):
        for _ in range(3):
            a = math.pi + c.rng.uniform(-1.5, 1.5)
            c.branche((x + c.rng.uniform(-0.3, 0.3), creux(x) - 0.5, 7.0), a, c.rng.uniform(2.4, 3.6), c.rng.uniform(-0.5, 0.9), 0.95)
    c.tube("d", [(x, creux(x), 7.2) for x in np.linspace(-8, 8, 9)], [0.4] * 9, mousse_verte, 6, 2)
    for i, x in enumerate((-6.4, -3.6, 3.6, 6.4)):
        c.boule("d", (x, creux(x) + 1.4, 5.0), (0.95,) * 3, BOULES[i % 2], 12, 9, partage="boule%d" % (i % 2))
    for i, x in enumerate(np.linspace(-7.4, 7.4, 9)):
        c.ampoule((x, creux(x) - 0.4 + (i % 2) * 1.2, 4.9), 0.3, 1)
    noeud(c, 0, creux(0) + 0.6, 4.8, 0.95, satin((178, 22, 30)))
    c.exporter_decor()

    c = Decor("couronne", 46, 512)
    for i in range(60):
        a = 2 * math.pi * i / 60
        x, y = math.sin(a) * 4.8, 16 - math.cos(a) * 4.8
        d = np.array([math.cos(a), math.sin(a), 0]) * 0.8 + c.rng.normal(0, 0.45, 3) + [0, 0, -0.55]
        d /= np.linalg.norm(d)
        lat = np.cross(d, [0, 0, 1.0])
        lat /= max(np.linalg.norm(lat), 1e-6)
        t = np.linspace(0, 1, 3)[:, None, None]
        for v in (lat, np.cross(d, lat)):
            P = np.array([x, y, 6.9]) + d * 3.2 * t + v * np.linspace(-1, 1, 3)[None, :, None] * 1.05
            c.surface("d", P, P + [0, 0, 1], aiguilles, 1.5, "rameau%d" % (i % 3), boucle=False, alpha=rameau)
    c.tube("d", [(math.sin(a) * 4.8, 16 - math.cos(a) * 4.8, 7.1) for a in np.linspace(0, 2 * math.pi, 17)], [0.8] * 17, ecorce, 7, 1)
    for i in range(9):
        a = 2 * math.pi * (i + 0.5) / 9
        c.boule("d", (math.sin(a) * 4.9, 16 - math.cos(a) * 4.9, 5.3), (0.62,) * 3, BOULES[0 if i % 3 else 1], 10, 8, partage="boule%d" % (0 if i % 3 else 1))
    for i in range(8):
        a = 2 * math.pi * i / 8
        c.ampoule((math.sin(a) * 5.4, 16 - math.cos(a) * 5.4, 5.2), 0.28, 1)
    noeud(c, 0, 20.9, 5.0, 1.15, satin((178, 22, 30)))
    c.exporter_decor()

    c = Decor("chaussette", 47)
    c.tube("d", [(-0.6, 9.4, 6.6), (-0.6, 13, 6.6), (-0.6, 17, 6.5), (0.2, 19.4, 6.4), (2.4, 20.4, 6.4), (4.4, 20.2, 6.4), (5.2, 19.9, 6.4)],
           [(2.1, 1.05), (2.0, 1.1), (1.95, 1.2), (2.2, 1.3), (1.9, 1.25), (1.5, 1.1), (0.4, 0.4)], rouge, 16, 5, relief=0.14)
    c.tube("d", [(-0.6, 7.4, 6.6), (-0.6, 8.6, 6.6), (-0.6, 10.2, 6.6)], [(2.4, 1.3), (2.65, 1.5), (2.4, 1.35)], peluche, 16, 4, relief=0.35, freq=1.6)
    c.tube("d", [(-2.4, 8, 6.9), (-2.7, 6, 7.2), (-2.0, 5.6, 7.3), (-1.9, 7.8, 6.9)], [0.18] * 4, or_, 6, 3)
    c.tube("d", [(0.6, 8, 6.2), (0.7, 4.6, 6.2), (1.5, 3.6, 6.2), (2.4, 4.2, 6.2), (2.4, 5.2, 6.2)], [0.36] * 5, sucre, 9, 5)
    boite(c, -1.6, 8, 6.4, 1.9, 2.4, 1.6, papier((22, 92, 50), (226, 184, 82), 2), 0.12)
    c.exporter_decor()

    c = Decor("sucre_orge", 48)
    c.tube("d", [(-2, 24, 0), (-2, 14, 0), (-2, 5, 0), (-1.6, 0.8, 0), (0.8, -1.4, 0), (3.4, -0.4, 0), (4.0, 2.6, 0), (3.8, 4.0, 0)], [1.15] * 8, sucre, 14, 7)
    noeud(c, -2, 10, -1.2, 0.9, satin((26, 104, 54)))
    c.boule("d", (-2, 23.6, 0), (4.4, 1.3, 4.0), neige, 16, 9, relief=0.25, plancher=24)
    c.exporter_decor()

    c = Decor("bonhomme_neige", 49, 512)
    c.boule("d", (0, 18.6, 0), (6.6, 5.9, 6.4), neige, 28, 20, relief=0.3, plancher=24)
    c.boule("d", (0, 9.6, 0), (4.8, 4.5, 4.7), neige, 26, 18, relief=0.22)
    c.boule("d", (0, 2.4, 0), (3.5, 3.4, 3.4), neige, 24, 16, relief=0.14)
    for k in (-1, 1):
        c.boule("d", (k * 1.2, 1.5, -3.05), (0.45, 0.5, 0.35), charbon, 9, 7)
        c.tube("d", [(k * 4.0, 8.6, 0), (k * 7.6, 5.6, -0.8), (k * 10.2, 4.4, -1.6)], [0.42, 0.32, 0.12], ecorce, 7, 4, relief=0.08)
        for d in (-1, 1):
            c.tube("d", [(k * 8.6, 5.1, -1.1), (k * 9.6, 5.1 - d * 1.2 - 0.9, -1.4 - d * 0.7)], [0.2, 0.05], ecorce, 5, 2)
    for i in range(6):
        a = -0.75 + i * 0.3
        c.boule("d", (math.sin(a) * 2.1, 3.3 + math.cos(a) * 0.9, -2.95), (0.24, 0.24, 0.2), charbon, 7, 5, partage="sourire")
    c.tube("d", [(0, 2.5, -3.0), (0, 2.6, -5.0), (0.1, 2.8, -7.0)], [0.62, 0.42, 0.05], carotte, 10, 4, relief=0.05)
    for i in range(3):
        c.boule("d", (0, 7.4 + i * 2.1, -4.75 + abs(i - 1) * 0.3), (0.45, 0.45, 0.3), charbon, 9, 6, partage="bouton")
    c.tube("d", anneau(3.7, 3.6, 5.7, 14), [(0.9, 0.95)] * 15, rouge, 9, 2, relief=0.2, freq=1.2)
    c.tube("d", [(1.8, 6.0, -3.6), (2.2, 9.0, -4.6), (2.4, 12, -4.6)], [(1.0, 0.35)] * 3, rouge, 9, 4)
    c.tube("d", [(0, -0.3, 0), (0, -0.5, 0)], [4.6, 4.6], charbon, 18, 1)
    c.boule("d", (0, -0.4, 0), (4.6, 0.28, 4.6), charbon, 18, 6)
    c.tube("d", [(0, -0.3, 0), (0, -3, 0), (0, -5.4, 0)], [2.9, 2.8, 3.1], charbon, 18, 3)
    c.boule("d", (0, -5.4, 0), (3.1, 0.25, 3.1), charbon, 18, 5)
    c.tube("d", anneau(2.98, 2.98, -1.3, 14), [(0.1, 0.55)] * 15, rouge, 6, 1)
    c.exporter_decor()

    c = Decor("boule_neige", 50)
    c.tube("d", [(0, 24, 0), (0, 22.8, 0), (0, 21.2, 0), (0, 20.8, 0)], [4.6, 4.7, 3.9, 3.6], bois_vernis, 20, 3)
    c.tube("d", anneau(3.75, 3.75, 20.9, 16), [0.3] * 17, or_, 7, 1)
    c.boule("d", (0, 20.4, 0), (3.5, 0.9, 3.5), neige, 16, 7, relief=0.15)
    for i in range(5):
        c.tube("d", [(0, 20.2 - i * 0.95, 0), (0, 18.6 - i * 0.95, 0)], [1.75 - i * 0.32, 0.1], mousse_verte, 10, 1, relief=0.05)
    c.ampoule((0, 14.6, 0), 0.3, 1)
    for i in range(26):
        d = c.rng.normal(size=3)
        d = d / np.linalg.norm(d) * c.rng.uniform(1.8, 3.4)
        c.boule("d", (d[0], 17 + min(d[1], 2.6), d[2]), (0.13,) * 3, neige, 4, 3, partage="flocon")
    # Le globe : seulement ses reflets, le reste est transparent.
    reflets = lambda p, s, t: np.where((np.hypot((s - 0.4) * 2.2, t - 0.3) < 0.09) | (np.hypot((s - 0.9) * 2.2, t - 0.3) < 0.07) | (np.abs(t - 0.2 - 0.05 * np.sin(s * 12)) < 0.006), 255, 0)
    c.boule("d", (0, 17, 0), (4.4, 4.4, 4.4), neige, 20, 14, alpha=reflets)
    c.exporter_decor()

    # Ampoules : quatre couleurs qui respirent, chacune à son tour.
    couleurs = np.array([(255, 52, 40), (255, 206, 92), (64, 150, 255), (72, 232, 96)], float)
    images = []
    for i in range(16):
        im = np.zeros((16, 16, 4), np.uint8)
        for k in range(4):
            eclat = 0.62 + 0.38 * math.cos(2 * math.pi * (i / 16 - k / 4))
            q = couleurs[k] * eclat + 255 * 0.12 * eclat
            y, x = 8 * (k // 2), 8 * (k % 2)
            im[y:y + 8, x:x + 8] = (*np.clip(q, 0, 255), 255)
            im[y + 2:y + 4, x + 3:x + 5, :3] = np.clip(q * 1.2 + 70, 0, 255)
        images.append(im)
    Image.fromarray(np.concatenate(images)).save(SORTIE / "textures/block/ampoules.png")
    (SORTIE / "textures/block/ampoules.png.mcmeta").write_text('{"animation":{"frametime":3,"interpolate":true}}\n')


def sucre(p, s, t):
    k = ((t * 9 + s * 1.0) % 1) < 0.42
    c = meler(uni(p, (242, 238, 232)), (190, 20, 28), k * 1.0)
    n = fbm(p, 1.5, 395, 3)
    eclat = np.exp(-((s - 0.45) / 0.06) ** 2) * 0.5
    return meler(c + n[..., None] * 8, (255, 255, 255), eclat), n * 0.15


# ---------------------------------------------------------------- Épée de Noël

# Demi-section de la lame, du fil gauche au fil droit : (largeur, épaisseur) relatives.
LAME = [(-1, 0), (-0.56, 0.86), (-0.32, 1), (-0.22, 0.55), (0, 0.38), (0.22, 0.55), (0.32, 1), (0.56, 0.86), (1, 0)]
GORGE = 0.66   # la gorge s'arrête aux deux tiers de la lame
FIN_LAME = 15.6


def acier(p, s, t):
    """Acier poli : biseaux, gorge gravée d'or, rayures d'affûtage et reflets peints."""
    u = (s * 2) % 1                       # position sur la face, d'un fil à l'autre
    face = np.where(s < 0.5, 0.0, 0.37)
    k = u * 8
    y = t * FIN_LAME
    gorge = 1 - rampe(GORGE - 0.03, GORGE, t)
    # Ton de chaque facette, comme un métal qui reflète un ciel sombre et un sol neigeux
    tons = np.interp(k, [0, 0.12, 0.2, 0.95, 1.05, 1.95, 2.05, 3, 4, 5, 5.95, 6.05, 6.95, 7.05, 7.8, 7.88, 8],
                     [250, 250, 200, 168, 134, 150, 70, 92, 118, 196, 214, 150, 128, 96, 122, 240, 250])
    plein = np.interp(k, [0, 0.12, 0.2, 0.95, 1.05, 4, 4.05, 6.95, 7.05, 7.8, 7.88, 8],
                      [250, 250, 200, 168, 146, 168, 118, 108, 92, 122, 240, 250])
    ton = tons * gorge + plein * (1 - gorge)
    # Grands reflets obliques et grain du polissage
    ton = ton * (1 + 0.2 * np.sin(y * 0.75 + u * 2.2 + face * 9) + 0.12 * np.sin(y * 1.9 - u * 3 + face * 20))
    ton = ton + 9 * bruit(np.stack([u * 70, y * 0.8, s * 0 + face], -1), 501) + 10 * fbm(np.stack([u * 2, y * 0.6, s * 0 + face], -1), 1.0, 502, 3)
    raies = bruit(np.stack([u * 9 + y * 5, u * 9 - y * 0.6, s * 0 + face], -1), 503)
    ton = ton + 40 * np.clip(raies - 0.55, 0, 1)
    # Acier bruni près de la garde
    ton = ton * (0.62 + 0.38 * rampe(0.0, 0.09, t))
    ton = 255 * np.clip(ton / 255, 0, 1) ** 0.72
    c = np.stack([ton * 0.95, ton * 0.985, ton * 1.04], -1)
    # Gravure dorée dans la gorge : flocons reliés par un filet
    x, v = (u - 0.5) * 2.6, ((y - 0.9) / 1.5) % 1 - 0.5
    v = v * 1.5
    a, d = np.arctan2(v, x), np.hypot(x, v)
    secteur = np.abs((a / (np.pi / 3)) % 1 - 0.5) * (np.pi / 3)
    bras = d * np.sin(np.pi / 6 - secteur)
    long_ = d * np.cos(np.pi / 6 - secteur)
    flocon = ((bras < 0.036) & (d < 0.4)) | ((np.abs(long_ - 0.23 - bras * 0.6) < 0.032) & (bras < 0.13))
    filet = (np.abs(x) < 0.028) & (np.abs(v) > 0.5)
    grave = 1.0 * (flocon | filet) * (gorge > 0.9) * (t > 0.05) * (t < GORGE - 0.05)
    c = meler(c, (236, 178, 66), grave * 0.95)
    return c, -grave * 0.35 + raies * 0.05


def acier_teinte(teinte):
    def m(p, s, t):
        c, relief = acier(p, s, t)
        return c * np.array(teinte), relief
    return m


def dorure(p, s, t):
    """Or poli : bandes de reflets sombres et claires, patine dans les creux."""
    u = (s * 2 + 0.05 * np.sin(t * 7)) % 1
    ton = np.interp(u, [0, 0.1, 0.17, 0.24, 0.36, 0.5, 0.6, 0.68, 0.8, 0.9, 1], [0.62, 0.8, 1.5, 1.0, 0.55, 0.3, 0.42, 1.05, 0.8, 0.45, 0.62])
    n = fbm(p, 1.8, 510, 4)
    c = uni(p, (236, 172, 64)) * (ton * (1 + 0.16 * n))[..., None]
    c = meler(c, (255, 240, 190), np.clip(ton - 1.05, 0, 1) * 1.3)
    c = meler(c, (46, 26, 12), rampe(0.25, 0.75, fbm(p, 1.1, 512, 4)) * 0.45)
    raies = bruit(p * 9, 514)
    return c + 12 * raies[..., None], n * 0.3


def poignee(cuir):
    """Lanière de cuir teint enroulée, bordée d'un cordon ivoire."""
    return lambda p, s, t: laniere(p, s, t, cuir)


def laniere(p, s, t, cuir):
    tour = (t * 9 + s) % 1
    cuir_ = fbm(p, 2.4, 520, 4)
    creux = np.minimum(tour, 1 - tour)
    c = uni(p, cuir) * (0.55 + 0.6 * np.sin(np.pi * tour) ** 0.7)[..., None] + cuir_[..., None] * 24
    c = meler(c, tuple(v * 0.4 for v in cuir), rampe(0.1, 0.6, fbm(p, 0.9, 523, 3)) * 0.5)
    cordon = 1 - rampe(0.07, 0.11, creux)
    torsade = 0.78 + 0.22 * np.sin((s * 26 + t * 40) * 2 * np.pi)
    c = meler(c, (224, 212, 186), cordon * 0.95) * (1 - cordon[..., None] * (1 - torsade[..., None]))
    return c, cuir_ * 0.5 + np.sin(np.pi * tour) * 1.2 + cordon * 1.2


# Une épée par couleur de cadeau : pierres, cuir de la poignée et teinte de l'acier
EPEES = [
    ("epee_noel_verte", (14, 140, 50), (18, 84, 38), (0.8, 1.0, 0.82)),
    ("epee_noel", (178, 10, 22), (120, 16, 22), (1, 1, 1)),
    ("epee_noel_bleue", (18, 84, 215), (20, 46, 124), (0.66, 0.9, 1.18)),
    ("epee_noel_or", (250, 176, 30), (150, 104, 28), (1.12, 0.88, 0.42)),
]


def epee(nom, gemme, cuir, teinte):
    c = Decor(nom, 60, 1024)
    # Lame : pointe en haut (y négatif), section à gorge
    rangs, centres = [], []
    for t in np.concatenate([np.linspace(0, 0.84, 22), np.linspace(0.87, 1, 9)]):
        l = 1.2 - 0.28 * t
        if t > 0.84:
            l *= max(0.0, 1 - ((t - 0.84) / 0.16) ** 1.7)
        e = 0.3 * (1 - 0.45 * t) * (1 if t < 0.84 else max(0.02, 1 - ((t - 0.84) / 0.16) ** 2.2))
        g = 1.0 if t < GORGE - 0.03 else max(0.0, (GORGE + 0.02 - t) / 0.05)
        demi = [(x * l, z * e if abs(x) > 0.3 or z == 0 else (z * g + (1.06 - 0.04 * abs(x)) * (1 - g)) * e) for x, z in LAME]
        tour_ = demi + [(-x, -z) for x, z in demi[1:]]
        rangs.append([(x, -t * FIN_LAME, z) for x, z in tour_])
        centres.append([(0, -t * FIN_LAME, 0)] * len(tour_))
    c.surface("d", np.array(rangs, float), np.array(centres, float), acier_teinte(teinte))
    # Garde : quillons courbés vers la lame, écusson et rubis
    c.tube("d", [(-3.3, -1.15, 0), (-2.9, -0.55, 0), (-1.6, -0.1, 0), (0, 0.05, 0), (1.6, -0.1, 0), (2.9, -0.55, 0), (3.3, -1.15, 0)],
           [(0.22, 0.24), (0.23, 0.25), (0.29, 0.32), (0.46, 0.46), (0.29, 0.32), (0.23, 0.25), (0.22, 0.24)], dorure, 14, 5, relief=0.03, finesse=1.3)
    for k in (-1, 1):
        c.boule("d", (k * 3.32, -1.3, 0), (0.38, 0.38, 0.38), dorure, 14, 10, partage="bouton", finesse=1.3)
        c.boule("d", (k * 1.75, -0.13, 0), (0.13, 0.43, 0.45), dorure, 16, 10, partage="bague")
        c.boule("d", (0, 0.02, k * 0.5), (0.42, 0.42, 0.24), verre(gemme), 14, 10, partage="rubis", finesse=1.6)
        c.tube("d", [(math.sin(a) * 0.45, 0.02 + math.cos(a) * 0.45, k * 0.53) for a in np.linspace(0, 2 * math.pi, 17)], [0.075] * 17, dorure, 6, 1, partage="serti")
    c.boule("d", (0, -0.1, 0), (1.32, 0.62, 0.5), dorure, 18, 12, relief=0.04, finesse=1.3)
    # Poignée renflée, viroles et pommeau
    c.tube("d", [(0, 0.45, 0), (0, 1.6, 0), (0, 2.8, 0), (0, 3.9, 0)], [(0.44, 0.38), (0.52, 0.45), (0.46, 0.4), (0.38, 0.34)], poignee(cuir), 18, 6, finesse=1.4)
    for y, r in ((0.55, 0.5), (3.85, 0.45)):
        c.boule("d", (0, y, 0), (r + 0.1, 0.15, r + 0.04), dorure, 18, 10, partage="virole")
    c.boule("d", (0, 4.5, 0), (0.76, 0.72, 0.44), dorure, 18, 12, relief=0.03, finesse=1.3)
    for k in (-1, 1):
        c.boule("d", (0, 4.5, k * 0.38), (0.34, 0.34, 0.18), verre(gemme), 14, 10, partage="rubis2", finesse=1.6)
    c.boule("d", (0, 5.22, 0), (0.2, 0.17, 0.2), dorure, 10, 8)
    # Couchée en diagonale comme une épée du jeu, centrée sur la case.
    milieu = (5.4 - FIN_LAME) / 2
    a = math.pi / 4
    c.tour = np.array([[math.cos(a), -math.sin(a), 0], [math.sin(a), math.cos(a), 0], [0, 0, 1]])
    c.origine = np.array([0, 16, 0]) - c.tour @ np.array([0, milieu, 0])
    c.exporter_decor()


if __name__ == "__main__":
    renne()
    for h in (False, True):
        lutin(h)
    mere_noel_douce()
    mere_noel(True)
    accessoires()
    decorations()
    for epee_ in EPEES:
        epee(*epee_)
