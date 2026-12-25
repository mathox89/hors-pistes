"""De quoi sculpter des créatures : maillages (assets/guetteur/maillages/*.bin), matières et textures haute définition.

Boîte à outils de noel.py (habitants du village) et de corps/sculpter.py (monstres) ; nécessite numpy et Pillow.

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


def feutre(p, s, t):
    trame = bruit(p * np.array([7, 7, 7]), 71) * 0.5 + bruit(p * 13, 72) * 0.5
    plis = fbm(p, (0.42, 0.16, 0.42), 73, 4)
    c = uni(p, (92, 13, 16)) * (1 + plis[..., None] * 0.75) + trame[..., None] * 14
    c = meler(c, (34, 22, 17), rampe(-0.1, 0.5, fbm(p, 0.3, 75, 5)) * 0.75)
    return sang(c, p, 77, 0.1), plis * 1.8 + trame * 0.22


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
    hauteur = None   # de l'atlas, si elle diffère de sa largeur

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
            blocs.append((int(max(4, min(w, T - 8))), int(max(4, min(h, (self.hauteur or T) - 8))), cle, i))
        blocs.sort(key=lambda b: -b[1])
        x = y = etage = 0
        for w, h, cle, i in blocs:
            if x + w + 2 * MARGE > T:
                x, y, etage = 0, y + etage, 0
            if y + h + 2 * MARGE > (self.hauteur or T):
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


# ---------------------------------------------------------------- Fourrure, cadeaux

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
