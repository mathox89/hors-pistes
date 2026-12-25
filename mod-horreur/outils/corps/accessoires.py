"""Ce qui se détache des corps : mèches, cornes, chaînes, cape, lunettes, cadeaux. Même outillage que creatures.py, os par os."""
import math

import numpy as np

import creatures as K
import noel
from creatures import (anneau, bruit, catmull, cheveu, cheveu_mouille, corne, cuir, fbm, fer, feutre, glace, halo, laiton,
                       langue, meche_blanche, oeil_blanc, orge, paquet)


class Tete:
    """Passe du repère du visage (visage.frag) à celui de l'os de la tête."""

    def __init__(self, k, centre, pivot):
        self.k, self.d = k, (centre[0] - pivot[0], centre[1] - pivot[1], centre[2] - pivot[2])

    def __call__(self, x, y, z):
        x0, y0 = x, y
        for _ in range(3):  # le visage est un peu de travers : visage.frag, gauchir()
            x0 = x - 0.035 * math.sin(y0 * 2.1 + 0.6) - 0.02 * math.sin(y0 * 5 + 1)
            y0 = y - 0.035 * x - 0.02 * math.sin(x * 4)
        return np.array([x0 * self.k + self.d[0], -(y0 * self.k + self.d[1]), -(z * self.k + self.d[2])])


def cheveu_gris(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 181)
    return K.uni(p, (128, 122, 114)) + n[..., None] * 34 - t[..., None] * 46, n * 0.7


def poil_sombre(p, s, t):
    n = bruit(np.stack([s * 9, t * 2.5, s * 0], -1), 201)
    return K.uni(p, (43, 33, 28)) + n[..., None] * 18 + t[..., None] * 26, n * 0.7


def barbe(p, s, t):
    c, r = meche_blanche(p, s, t)
    return c * np.array([0.74, 0.70, 0.62]), r


def ecarlate(p, s, t):
    c, r = feutre(p, s, t)
    return c * 0.8, r


def boucle(c, y, z, e, r):
    for a, b in (((-e, y - e), (e, y - e)), ((e, y - e), (e, y + e)), ((e, y + e), (-e, y + e)), ((-e, y + e), (-e, y - e)), ((0, y), (e, y))):
        c.tube("torse", [(a[0], a[1], z), ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, z - 0.06), (b[0], b[1], z)], [r] * 3, laiton, 6, 2)


def guetteur(c, T, echelle):
    for i in range(70):  # quelques longs cheveux collés au crâne
        a = c.rng.uniform(-2.5, 2.5)
        y = c.rng.uniform(0.75, 1.1)
        r = math.sqrt(max(0, 1 - ((y - 0.42) / 0.86) ** 2)) * 0.98
        c.meche("tete", T(math.sin(a) * 0.78 * r, y, -0.18 - math.cos(a) * 0.95 * r), (math.sin(a) * 0.35, 0.8, math.cos(a) * 0.3), c.rng.uniform(4, 10), 0.09, cheveu, 0.9, 0.1)
    for k in (-1, 1):
        c.boule("tete", T(k * 0.31, 0.15, 0.60), (0.2, 0.2, 0.13), oeil_blanc, 8, 6, partage="pupille")


def noel_(c, T, geant):
    for _ in range(290):  # la barbe
        a = c.rng.uniform(-1.5, 1.5)
        y = c.rng.uniform(-1.55, -0.85)
        c.meche("machoire", c.J(T(math.sin(a) * 0.60, y, 0.22 + math.cos(a) * 0.44)), (math.sin(a) * 0.45, 0.95, -math.cos(a) * 0.45),
                c.rng.uniform(3.5, 7.5) * (1.55 if geant else 1), c.rng.uniform(0.13, 0.25), barbe, 0.6, 0.24)
    bout = T(-0.35, 2.42, -0.42)
    c.boule("tete", bout, (1.25,) * 3, K.fourrure_blanche, 14, 11, relief=0.45, freq=1.5)
    for _ in range(50):
        d = c.rng.normal(size=3)
        d /= np.linalg.norm(d)
        c.meche("tete", bout + d * 1.05, d, 1.1, 0.13, K.meche_propre, 0.2, 0.3)
    if geant:
        boucle(c, -0.5, -3.55, 1.25, 0.3)
        for k in (-1, 1):
            c.tube("torse", [(k * 3.4, -17.0, 5.0), (k * 3.7, -20.6, 1.6), (k * 3.4, -18.2, -3.4), (k * 3.6, -12.0, -4.0), (k * 4.4, -6.5, -1.7), (k * 4.7, -5.0, 4.4)], [(0.34, 0.8)] * 6, cuir, 8, 6)
        cadeaux = (((-3.6, -25.0, 9.6), (6.4, 6.8, 6.0), (0.1, 0.4, -0.16), (96, 16, 20), (150, 116, 44)), ((4.4, -26.2, 10.8), (5.6, 9.2, 5.4), (-0.06, -0.3, 0.2), (20, 58, 32), (130, 24, 26)),
                   ((0.2, -24.0, 14.6), (6.2, 5.4, 4.6), (-0.2, 0.15, 0.08), (26, 44, 88), (150, 150, 154)), ((0.8, -28.4, 8.6), (4.4, 4.4, 4.4), (0.12, 0.75, -0.1), (132, 98, 34), (96, 16, 20)))
        a, r = np.linspace(0, 2 * np.pi, 25)[None, :], np.linspace(0.02, 1, 8)[:, None] * 2.9
        for k in (-1, 1):  # deux braises, vues de loin entre les arbres
            centre = T(k * 0.30, 0.16, 0.90)
            c.boule("tete", T(k * 0.30, 0.16, 0.765), (0.42, 0.42, 0.22), K.oeil_braise, 10, 8, partage="pupille")
            disque = centre + np.stack([np.sin(a) * r, np.cos(a) * r, r * 0.12 * np.ones_like(a)], -1)
            c.surface("tete", disque, np.broadcast_to(centre + (0, 0, 1), disque.shape), halo, alpha=lambda p, s, t: s * 0 + 8)
    else:
        boucle(c, -1.0, -8.35, 1.6, 0.36)
        for k in (-1, 1):
            c.tube("torse", [(k * 3.6, -13.0, 5.2), (k * 4.6, -17.2, 2.0), (k * 4.8, -14.6, -4.4), (k * 5.4, -8.6, -7.0), (k * 7.5, -3.6, -3.6), (k * 6.6, -2.4, 4.6)], [(0.36, 0.85)] * 6, cuir, 8, 6)
        cadeaux = (((-2.6, -16.4, 8.6), (4.6, 5.0, 4.4), (0.1, 0.4, -0.16), (96, 16, 20), (150, 116, 44)), ((3.2, -17.4, 9.2), (4.2, 6.6, 4.0), (-0.06, -0.3, 0.2), (20, 58, 32), (130, 24, 26)),
                   ((0.2, -15.6, 11.6), (4.4, 3.8, 3.4), (-0.2, 0.15, 0.08), (26, 44, 88), (150, 150, 154)), ((0.5, -19.0, 7.6), (3.2, 3.2, 3.2), (0.12, 0.75, -0.1), (132, 98, 34), (96, 16, 20)))
        for x, z, k in ((5.6, 10.6, 1), (-4.6, 6.8, -1)):
            c.tube("torse", [(x, -13.0, z), (x + k * 0.5, -17.4, z), (x + k * 1.0, -20.6, z), (x + k * 2.2, -21.6, z), (x + k * 3.1, -20.4, z)], [0.5] * 5, orge, 9, 5, finesse=1.6)
    for centre, taille, tour, couleur, ruban in cadeaux:
        paquet(c, centre, taille, tour, couleur, ruban)


def touffes(c, os, axe, rayons, n, longueur, epaisseur=0.26):
    A = catmull(axe, 6)
    R = catmull([(r, r) if np.isscalar(r) else r for r in rayons], 6)
    for _ in range(n):
        i = c.rng.integers(len(A))
        a = c.rng.uniform(0, 2 * math.pi)
        d = np.array([math.sin(a), 0, math.cos(a)])
        c.meche(os, A[i] + d * [R[i][0], 0, R[i][1]] * 0.9, d * 0.42 + [0, 0.9, 0], longueur * c.rng.uniform(0.6, 1.3), epaisseur * c.rng.uniform(0.7, 1.3), poil_sombre, 0.35, 0.2)


def krampus(c, T, echelle):
    touffes(c, "torse", [(0, -10.0, 0.2), (0, -12.6, 0.4), (0, -15.4, 0.0), (0, -17.0, -1.0)], [(5.0, 3.6), (5.2, 3.4), (3.6, 3.2), (2.6, 2.8)], 230, 3.8)
    touffes(c, "bassin", [(0, -1.4, 0), (0, 1.4, 0)], [(3.4, 2.7), (3.3, 2.6)], 90, 3.6)
    for _ in range(90):  # barbiche
        a = c.rng.uniform(-1.2, 1.2)
        c.meche("machoire", c.J(T(math.sin(a) * 0.22, c.rng.uniform(-1.6, -1.15), 0.30 + math.cos(a) * 0.18)), (math.sin(a) * 0.3, 1, -0.2), c.rng.uniform(2.5, 6), 0.19, poil_sombre, 0.4, 0.2)
    for _ in range(150):  # crinière
        a = c.rng.uniform(0.9, 2 * math.pi - 0.9)
        y = c.rng.uniform(-0.8, 1.0)
        r = math.sqrt(max(0, 1 - ((y - 0.1) / 1.25) ** 2))
        c.meche("tete", T(math.sin(a) * 0.96 * r, y, -0.45 + math.cos(a) * 0.78 * r), (math.sin(a) * 0.8, 0.35, -math.cos(a) * 0.9), c.rng.uniform(2.5, 5.5), 0.24, poil_sombre, 0.45, 0.25)
    c.os("langue", "machoire", tuple(c.J(T(0, -0.72, 0.55))))
    c.tube("langue", [(0, 0, 1.4), (0, -0.1, -0.6), (0.1, 0.5, -1.8), (0.25, 2.0, -2.3), (0.15, 4.2, -2.1), (-0.2, 6.2, -1.5)], [(0.75, 0.3), (0.8, 0.32), (0.75, 0.3), (0.62, 0.27), (0.42, 0.2), 0.05], langue, 10, 5, relief=0.08, finesse=1.5)
    for k in (-1, 1):  # cornes en spirale, annelées
        base = T(k * 0.40, 0.86, 0.26)
        pts, r = [], []
        for i in range(13):
            t = i / 12
            a = -0.5 + t * 4.4
            e = 4.0 * (1 - 0.42 * t)
            pts.append((base[0] + k * (0.5 + t * 6.6 + 0.6 * math.sin(a)), base[1] - 2.6 - math.sin(a) * e * 0.9 - t * 1.4, base[2] + 3.2 - math.cos(a) * e))
            r.append(1.22 * (1 - t) ** 0.72 + 0.04)
        c.tube("tete", [tuple(base + (0, 1.1, 0.5))] + pts, [1.25] + r, corne, 16, 5, relief=0.14, freq=1.2, finesse=1.3)
    # Cape en lambeaux
    n, m = 31, 25
    U, V = np.meshgrid(np.linspace(-1, 1, n), np.linspace(0, 1, m))
    a = U * (1.75 - 0.35 * V)
    pli = np.sin(U * 17) * (0.15 + 0.75 * V) + np.sin(U * 9 + 1) * 0.5 * V
    cape = np.dstack([np.sin(a) * (5.9 + 2.4 * V), V * 24.0 - 0.9 * np.abs(np.sin(a)) * (1 - V), np.cos(a) * (4.0 + 2.6 * V) + pli + 0.4])
    c.os("cape", "torse", (0, -13.9, 0.3))
    dechire = lambda p, s, t: np.where(t > 0.86 - 0.22 * bruit(np.stack([s * 15, s * 0, s * 0], -1), 5) + 0.1 * fbm(p, 0.8, 6), 0, np.where((fbm(p, 0.32, 8) > 0.44) & (t > 0.35), 0, 255))
    c.surface("cape", cape, cape * [0, 1, 0], ecarlate, boucle=False, alpha=dechire, finesse=0.8)
    K.bourrelet(c, "torse", [(math.sin(t) * 5.5, -14.2 + 0.6 * math.cos(t), 0.2 + math.cos(t) * 3.9) for t in np.linspace(-2.2, 2.2, 11)], 1.0, 110)

    def maillon(os, p, d, tourne):
        d = np.asarray(d, float) / np.linalg.norm(d)
        s = np.cross(d, (0, 0, 1.0)) if abs(d[2]) < 0.9 else np.cross(d, (0, 1.0, 0))
        s /= np.linalg.norm(s)
        if tourne:
            s = np.cross(d, s)
        c.tube(os, [np.asarray(p) + d * math.cos(q) * 0.82 + s * math.sin(q) * 0.48 for q in np.linspace(0, 2 * math.pi, 9)], [0.17] * 9, fer, 6, 1, partage="maillon")
    trajet = catmull([(-4.9, -13.9, -2.2), (-1.9, -10.4, -4.4), (1.7, -6.4, -3.9), (3.8, -2.8, -2.5), (3.4, -1.8, 2.4), (-0.5, -5.2, 3.9), (-4.6, -10.8, 3.6), (-5.4, -13.9, 0.2)], 7)
    for i in range(len(trajet) - 1):
        maillon("torse", trajet[i], trajet[i + 1] - trajet[i], i % 2)
    for i in range(5):
        a = -0.9 + i * 0.45
        c.boule("bassin", (math.sin(a) * 3.9, -0.4 + 0.5 * math.cos(a * 2), -math.cos(a) * 3.2), (0.75,) * 3, laiton, 12, 9, partage="grelot", finesse=1.6)
    for nom, k in (("droit", -1), ("gauche", 1)):
        touffes(c, "bras_" + nom, [(0, 0, 0), (0, 5, 0), (0, 10, 0)], [1.75, 1.35, 1.0], 80, 2.8)
        touffes(c, "avant_bras_" + nom, [(0, 0, 0), (0, 3.5, 0), (0, 7, 0)], [1.05, 1.2, 0.8], 70, 3.0)
        touffes(c, "cuisse_" + nom, [(0, 0, 0), (0, 4, 0), (0, 9, 0)], [(2.1, 2.4), (1.8, 2.1), 1.1], 120, 3.2)
        touffes(c, "tibia_" + nom, [(0, 0, 0), (0, 4, 0.3), (0, 8.0, 0)], [1.15, 1.0, 0.8], 90, 2.8)
        c.tube("avant_bras_" + nom, anneau(0.95, 1.0, 9.4, 10), [(0.28, 0.6)] * 11, fer, 8, 2)
        for i in range(5):
            maillon("avant_bras_" + nom, (k * 1.3, 10.0 + i * 1.1, 0.2), (0.05, 1, 0), i % 2)


def lutin(c, T, echelle):
    boucle(c, -0.1, -2.62, 0.55, 0.14)
    for i in range(7):
        a = 2 * math.pi * (i + 0.5) / 7
        c.boule("torse", (math.sin(a) * 2.75, -4.75, math.cos(a) * 2.4), (0.27,) * 3, laiton, 8, 6, partage="grelotin")
    for i in range(3):
        c.boule("torse", (0, -4.4 + i * 1.5, -2.25), (0.27, 0.27, 0.16), noel.or_, 8, 6, partage="bouton")
    c.boule("tete", T(-0.35, 2.46, -0.42), (0.62,) * 3, laiton, 12, 9)
    for _ in range(46):  # cheveux rares sous le bonnet
        a = c.rng.uniform(1.0, 2 * math.pi - 1.0)
        c.meche("tete", T(math.sin(a) * 0.74, 0.62, -0.15 + math.cos(a) * 0.82), (math.sin(a) * 0.5, 0.9, -math.cos(a) * 0.5), c.rng.uniform(1.5, 4), 0.1, cheveu, 0.5, 0.25)


def mere(c, T, echelle):
    for _ in range(230):  # cheveux filasse
        a = c.rng.uniform(-math.pi, math.pi)
        face = abs(a) < 0.62
        if face and c.rng.random() < 0.9:
            continue
        s, k, e = math.sin(a), math.cos(a), c.rng.uniform(1.0, 1.1)
        bas = c.rng.uniform(-3.4, -0.7)
        j = c.rng.uniform(-0.16, 0.16, 2)
        pts = [T(0.35 * s, 1.36, -0.22 + 0.4 * k), T(0.78 * s * e, 1.0, -0.22 + 0.86 * k * e), T(0.94 * s * e, 0.35, -0.2 + 1.02 * k * e),
               T(0.95 * s * e + j[0], -0.7, -0.18 + 1.0 * k * e + j[1]), T(1.0 * s * e + j[0] * 2, bas, -0.15 + 0.98 * k * e + j[1] * 2)]
        r = c.rng.uniform(0.13, 0.26) * (0.5 if face else 1)
        c.tube("tete", pts, [r * 0.8, r, r, r * 0.8, r * 0.1], cheveu_gris, 3, 2, partage="cheveu%d" % (i6(c)))
    for k in (-1, 1):  # lunettes tordues
        c.tube("tete", [T(k * 0.315 + math.sin(a) * 0.215, 0.13 + k * 0.015 + math.cos(a) * 0.215, 0.92 - 0.30 * (0.315 + k * math.sin(a) * 0.215) ** 2) for a in np.linspace(0, 2 * math.pi, 19)], [0.085] * 19, laiton, 6, 2)
        c.tube("tete", [T(k * 0.52, 0.16, 0.84), T(k * 0.76, 0.14, 0.45), T(k * 0.84, 0.10, 0.0)], [0.075] * 3, laiton, 6, 2)
    c.tube("tete", [T(-0.11, 0.16, 0.92), T(0, 0.20, 0.96), T(0.11, 0.16, 0.92)], [0.08] * 3, laiton, 6, 2)
    c.boule("torse", (0, -7.2, -4.35), (0.7, 0.7, 0.35), noel.or_, 12, 8)
    c.tube("main_droit", [(-0.3, 3.0, z) for z in (-5.3, -4.9, -2.2, 0.6, 3.3, 3.7)], [0.3, 0.95, 0.95, 0.95, 0.95, 0.3], noel.bois_vernis, 14, 3, taches=[((-0.3, 3.0, -4), 2.8, (50, 5, 6), 0.95)])
    for a, b in ((-7.4, -5.2), (3.6, 5.8)):
        c.tube("main_droit", [(-0.3, 3.0, a), (-0.3, 3.0, b)], [0.42, 0.36], noel.bois_vernis, 9, 2)


def i6(c):
    return int(c.rng.integers(6))


def noyee(c, T, echelle):
    for _ in range(420):  # longs cheveux trempés, plaqués au crâne puis pendants
        a = c.rng.uniform(-math.pi, math.pi)
        face = abs(a) < 0.75
        if face and c.rng.random() < 0.94:
            continue
        s, k, e = math.sin(a), math.cos(a), c.rng.uniform(1.0, 1.09)
        raie = c.rng.uniform(-0.6, 0.5)
        bas = c.rng.uniform(-4.6, -2.2) if not face else c.rng.uniform(-3.0, -0.6)
        dx, dz = c.rng.uniform(-0.14, 0.14, 2)
        pts = [T(0.05 * np.sign(s), 1.42 - 0.35 * raie ** 2, raie * 0.8 - 0.2), T(0.62 * s * e, 1.18, -0.2 + 0.72 * k * e), T(0.93 * s * e, 0.45, -0.2 + 1.06 * k * e),
               T(0.98 * s * e, -0.7, -0.14 + 1.06 * k * e), T(1.0 * s * e + dx * 0.5, (bas - 0.7) / 2, -0.1 + 1.05 * k * e + dz * 0.5), T(0.95 * s * e + dx, bas, -0.1 + 1.02 * k * e + dz)]
        r = c.rng.uniform(0.15, 0.3) * (0.6 if face else 1)
        c.tube("tete", pts, [r * 0.8, r, r, r * 0.9, r * 0.7, r * 0.1], cheveu_mouille, 3, 2, partage="cheveu%d" % i6(c))
    for i in range(22):  # la glace lui perce le dos
        x, y = c.rng.uniform(-2.3, 2.3), c.rng.uniform(-11.6, -2.5)
        l = c.rng.uniform(1.8, 5.4) * (1.25 - abs(x) * 0.2)
        d = np.array([x * 0.22 + c.rng.uniform(-0.25, 0.25), c.rng.uniform(-0.95, -0.1), 1.0])
        d /= np.linalg.norm(d)
        p, r = np.array([x, y, 1.2]), c.rng.uniform(0.35, 0.75)
        c.tube("torse", [p, p + d * l * 0.55, p + d * l], [r, r * 0.7, 0.03], glace, 6, 2, finesse=1.3)
    for nom, k in (("droit", -1), ("gauche", 1)):
        for i in range(6):
            y = 1.2 + i * 1.6
            c.tube("avant_bras_" + nom, [(0, y, 0.3), (k * 0.1, y + 0.5, 0.9), (k * 0.1, y + 0.9, 1.3 + c.rng.uniform(0, 1.0))], [0.26, 0.17, 0.02], glace, 5, 2)
