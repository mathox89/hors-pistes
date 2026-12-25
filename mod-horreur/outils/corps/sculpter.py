"""Les monstres d'un seul tenant : surface implicite (corps.frag) -> maillage allégé par Blender -> texture 2048 -> peau souple sur les os.

Usage : python3 outils/corps/sculpter.py nom... (numpy, Pillow, bpy ; Node, Playwright et Chromium pour le calcul)
Écrit maillages/nom.bin (format « peau », lu par Maillage.java), textures/entity/nom.png et nom_yeux.png.
"""
import math
import struct
import sys
import time
from pathlib import Path

import numpy as np

ICI = Path(__file__).resolve().parent
sys.path[:0] = [str(ICI), str(ICI.parent)]
import bpy  # noqa: E402

bpy.utils.expose_bundled_modules()
import openvdb  # noqa: E402
from PIL import Image  # noqa: E402

import accessoires as A  # noqa: E402
import creatures as K  # noqa: E402
from forme import Forme  # noqa: E402

COTE, BANDE = 2048, 512          # la bande du bas de l'atlas est réservée aux accessoires
ECART, PATTE = 0.62, 0.07        # comme dans corps.frag
PEAU, DENT, GENCIVE, LANGUE, OEIL, CHEVEU, FEUTRE, FOURRURE, CORNE, METAL = range(1, 11)
BORD, CUIR, TOILE, LINGE, POIL, GRIFFE, GLACE, LINCEUL, RAYURE, COLLERETTE = range(12, 22)

# qui, variante, boîte, maille, faces ; os : bassin, tête (y, z), épaule, bras, avant-bras, hanche, cuisse, tibia ; visage : taille, centre, haut de bouche
MONSTRES = {
    "guetteur": dict(qui=0, boite=((-22, -.3, -6), (22, 45, 9)), maille=.085, faces=15000, os=(20, (35, .6), (4.3, 32.4, -.2), 11, 11, 1.9, 10, 9), k=3.75, centre=(0, 39.1, .5), haut=.60,
                     rayons=(1.0, .75, 1.2, .85, 3.0), extra=A.guetteur, graine=13),
    "pere_noel_geant": dict(qui=1, boite=((-27, -.3, -21), (27, 71, 11)), maille=.14, faces=17000, os=(30.8, (52.4, 2.4), (4.7, 50, -.2), 15, 14.5, 2.5, 15, 14), k=5.0, centre=(0, 57.2, 2.6), haut=.46,
                            rayons=(1.8, 1.4, 1.9, 1.4, 3.7), extra=lambda c, T, e: A.noel_(c, T, True), graine=91),
    "pere_noel": dict(qui=1, variante=1, boite=((-24, -.3, -17), (24, 52, 11)), maille=.13, faces=17000, os=(16, (33.2, 2.2), (7, 30.6, -.3), 9.5, 9, 3.4, 7.5, 6.7), k=5.2, centre=(0, 38.3, 2.4), haut=.46,
                      rayons=(2.6, 2.1, 2.9, 2.3, 6.4), extra=lambda c, T, e: A.noel_(c, T, False), graine=24),
    "krampus": dict(qui=2, boite=((-24, -.3, -8), (24, 48, 11)), maille=.10, faces=15000, os=(20, (35.6, 2.4), (5.3, 32.8, 0), 11, 10.5, 2.4, 9.5, 8.5), k=4.3, centre=(0, 40.2, 2.9), haut=.52,
                    rayons=(1.7, 1.2, 2.0, 1.1, 4.2), extra=A.krampus, graine=66),
    "lutin_horreur": dict(qui=3, boite=((-9, -.3, -5), (9, 27, 6)), maille=.055, faces=13000, os=(8, (15, .2), (2.4, 13.8, 0), 3.4, 3.2, 1.15, 3.6, 3.2), k=3.1, centre=(0, 18.1, .2), haut=.36,
                          rayons=(.95, .75, 1.0, .65, 2.1), extra=A.lutin, graine=77),
    "mere_noel_horreur": dict(qui=4, boite=((-15, -.3, -8), (15, 34.5, 9)), maille=.08, faces=15000, os=(12, (24, .6), (3.8, 22.2, 0), 6.2, 5.8, 1.8, 5.2, 5.2), k=3.8, centre=(0, 28.1, .5), haut=.54,
                              rayons=(1.5, 1.15, 1.6, 1.1, 3.3), extra=A.mere, graine=51),
    "noyee": dict(qui=5, boite=((-20, -.3, -7), (20, 42, 9)), maille=.08, faces=15000, os=(19, (32.6, .4), (3.5, 30.4, -.2), 10.5, 10.5, 1.6, 9.5, 8.5), k=3.35, centre=(0, 36.4, .4), haut=.56,
                  rayons=(.85, .65, 1.05, .75, 2.5), extra=A.noyee, graine=57),
}


def rampe(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


# ---------------------------------------------------------------- Squelette

def rotation(r):
    (cx, sx), (cy, sy), (cz, sz) = ((math.cos(a), math.sin(a)) for a in r)
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


def squelette(m):
    """Os du jeu (y vers le bas, sol à 24) et rotations de la pose sculptée, bras écartés et bouche entrouverte."""
    by, (ty, tz), (ex, ey, ez), b1, b2, hx, c1, c2 = m["os"]
    k, (_, hy, hz) = m["k"], m["centre"]
    ouverture = 0.58 * m["haut"]
    os = [("bassin", "", (0, 24 - by, 0), (0, 0, 0)), ("torse", "bassin", (0, 0, 0), (0, 0, 0)), ("tete", "torse", (0, by - ty, -tz), (0, 0, 0)),
          ("machoire", "tete", (0, -(hy - .39 * k - ty), -(hz - .15 * k - tz)), (ouverture, 0, 0))]
    for nom, s in (("droit", -1), ("gauche", 1)):
        os += [("bras_" + nom, "torse", (s * ex, by - ey, -ez), (0, 0, -s * ECART)), ("avant_bras_" + nom, "bras_" + nom, (0, b1, 0), (0, 0, 0)),
               ("main_" + nom, "avant_bras_" + nom, (0, b2, 0), (0, 0, 0)), ("cuisse_" + nom, "bassin", (s * hx, 0, 0), (0, 0, -s * PATTE)),
               ("tibia_" + nom, "cuisse_" + nom, (0, c1, 0), (0, 0, 0)), ("pied_" + nom, "tibia_" + nom, (0, c2, 0), (0, 0, s * PATTE))]
    return os


def matrices(os):
    M = {}
    for nom, parent, pivot, pose in os:
        L = np.eye(4)
        L[:3, :3], L[:3, 3] = rotation(pose), pivot
        M[nom] = M[parent] @ L if parent else L
    return M


def poids(m, P, mat, noms):
    """Part de chaque os dans le mouvement de chaque point (repère sculpté, y vers le haut)."""
    by, _, (ex, ey, ez), b1, b2, hx, c1, c2 = m["os"]
    rb, ra, rc, rt, rtorse = m["rayons"]
    W = {n: np.zeros(len(P)) for n in noms}
    x, y, z = P.T
    q = np.abs(x)
    e = rb * 0.45

    def local(px, py, a):  # repère du membre ; t = distance le long de l'os
        dx, dy = q - px, y - py
        return dx * math.cos(a) + dy * math.sin(a), -(-dx * math.sin(a) + dy * math.cos(a))
    lx, t = local(ex, ey, ECART)
    lz = z - ez
    dbras = np.hypot(np.hypot(lx, lz), np.maximum(0, -t) * 1.0) - rb
    # le torse : une capsule large, plate
    dtorse = np.hypot(np.hypot(np.maximum(q - rtorse * .35, 0), z * 1.1), np.maximum(0, y - (ey - .6 * rb))) - rtorse * .65
    wb = rampe(-e * 2.2, e * 2.2, dtorse - dbras) * rampe(-1.3 * rb, .8 * rb, t)
    # loin de l'épaule, un point est au bras ou au tronc, jamais entre les deux
    loin = rampe(1.6 * rb, 2.8 * rb, t)
    wb = wb * (1 - loin) + loin * rampe(-.12, .12, dtorse - dbras)
    # les jambes
    jx, s = local(hx, by, PATTE)
    lat = rampe(-rc * .55, rc * .55, x)
    djambe = np.hypot(jx, z)
    wj = rampe(-.9 * rc, 1.5 * rc, s)
    genou, chevilles = rampe(c1 - 1.3 * rt, c1 + 1.3 * rt, s), rampe(c1 + c2 - 1.1 * rt, c1 + c2 + .3 * rt, s)
    if m["qui"] == 4:  # la robe suit les cuisses de loin, sans épouser les genoux
        robe = ~np.isin(mat, (CUIR,)) & (y < by)
        wj, genou, chevilles = np.where(robe, wj * .55, wj), np.where(robe, 0, genou), np.where(robe, 0, chevilles)
    if m["qui"] == 1:
        bas = by - (8.2 if not m.get("variante") else 5.6)
        manteau = (y > bas) & (y < by + 1) & ((djambe > rc * 1.05) | (mat == FOURRURE))
        wj, genou = np.where(manteau, wj * .6, wj), np.where(manteau, 0, genou)
    if m["qui"] == 5:
        voile = mat == LINCEUL
        wj, genou, chevilles = np.where(voile, wj * .7, wj), np.where(voile, 0, genou), np.where(voile, 0, chevilles)
    if m["qui"] == 3:
        jupe = (mat == FEUTRE) & (y > by - 2.6)
        wj, genou = np.where(jupe, wj * .6, wj), np.where(jupe, 0, genou)
    # la tête : le cou se partage, le reste lui appartient
    k, c = m["k"], np.array(m["centre"])
    T = (P - c) / k
    X = T.copy()
    X[:, 0] += .035 * np.sin(T[:, 1] * 2.1 + .6) + .02 * np.sin(T[:, 1] * 5 + 1)
    X[:, 1] += .035 * X[:, 0] + .02 * np.sin(X[:, 0] * 4)
    portee = np.linalg.norm(T - (0, .1, 0), axis=1) < 2.9
    wt = np.where(portee, rampe(-1.55, -.95, T[:, 1] + .25 * T[:, 2]), 0) * (np.hypot(T[:, 0], T[:, 2]) < 1.35)
    sur = np.isin(mat, (DENT, GENCIVE, LANGUE, OEIL, CHEVEU, CORNE)) | (portee & (T[:, 1] > .3))
    wt = np.where(sur, 1.0, wt)
    if m["qui"] in (1, 3, 4):   # les cols restent aux épaules
        wt = np.where(~sur & (mat != PEAU), 0, wt)
    # la mâchoire : franche entre les lèvres, progressive dans les joues
    o = .5 * m["haut"]
    milieu = -.42 - o * .62
    if m["qui"] == 3:
        milieu = milieu + .75 * X[:, 0] ** 2 * 1.35 * (np.abs(X[:, 0]) < .6)
    large = {0: .34, 1: .42, 2: .44, 3: .52, 4: .34, 5: .36}[m["qui"]] * .94
    flou = .03 + .42 * rampe(large * .85, large + .30, np.abs(X[:, 0])) + .30 * rampe(.45, -.1, X[:, 2])
    wm = rampe(flou, -flou, X[:, 1] - milieu)
    wm = wm * rampe(-.30, .12, X[:, 2]) * np.where(X[:, 1] < -1.05, rampe(-.1, .35, X[:, 2] - .35 * (X[:, 1] + 1.05)), 1)
    dedans = np.isin(mat, (DENT, GENCIVE))
    wm = np.where(dedans, X[:, 1] < milieu, wm)
    wm = np.where(mat == LANGUE, 1.0, wm)
    if m["qui"] == 1:
        wm = np.where(mat == CHEVEU, rampe(-.45, -.85, X[:, 1]) * rampe(-.35, .15, X[:, 2]), wm)
    wm = wm * wt * (X[:, 1] < .1)
    if m["qui"] == 1:  # la hotte
        fond = -3.6 if not m.get("variante") else -5.4
        hotte = (mat == TOILE) | ((mat == FOURRURE) & (z < fond - 1.5) & (y > by + 9) & (q < rtorse * 3))
        for w in (wb, wj, wt):
            w[hotte] = 0
    tronc = (1 - wb) * (1 - wt)
    haut = rampe(by - .4, by + 3.4, y)
    if m["qui"] == 1:
        haut[hotte] = 1
    W["tete"], W["machoire"] = (1 - wb) * (wt - wm), (1 - wb) * wm
    W["torse"], W["bassin"] = tronc * haut, tronc * (1 - haut) * (1 - wj)
    for nom, cote in (("droit", x < 0), ("gauche", x >= 0)):
        a = wb * cote
        coude, poignet = rampe(b1 - 1.25 * ra, b1 + 1.25 * ra, t), rampe(b1 + b2 - .9 * ra, b1 + b2 + .7 * ra, t)
        W["bras_" + nom], W["avant_bras_" + nom], W["main_" + nom] = a * (1 - coude), a * coude * (1 - poignet), a * poignet
        j = tronc * (1 - haut) * wj * (lat if nom == "gauche" else 1 - lat)
        W["cuisse_" + nom], W["tibia_" + nom], W["pied_" + nom] = j * (1 - genou), j * genou * (1 - chevilles), j * chevilles
    return np.stack([W[n] for n in noms], 1)


def quatre(W):
    I = np.argsort(-W, 1)[:, :4]
    V = np.take_along_axis(W, I, 1)
    V[V < .02] = 0
    return I, V / np.maximum(V.sum(1, keepdims=True), 1e-9)


# ---------------------------------------------------------------- Blender

def objet(P, F, nom="corps"):
    me = bpy.data.meshes.new(nom)
    me.from_pydata(P.tolist(), [], F.tolist())
    o = bpy.data.objects.new(nom, me)
    bpy.context.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    o.select_set(True)
    return o


def alleger(o, faces, groupe=None):
    n = sum(len(p.vertices) - 2 for p in o.data.polygons)
    d = o.modifiers.new("d", "DECIMATE")
    d.ratio = min(1, faces / n)
    if groupe:
        d.vertex_group, d.vertex_group_factor = groupe, 1.0
    bpy.ops.object.modifier_apply(modifier="d")


def lire(o):
    me = o.data
    P = np.empty(len(me.vertices) * 3)
    me.vertices.foreach_get("co", P)
    F = np.array([(tuple(p.vertices) * 2)[:4] if len(p.vertices) == 4 else (*p.vertices, p.vertices[2]) for p in me.polygons])
    L = np.array([(*p.loop_indices,)[:4] if len(p.loop_indices) == 4 else (*p.loop_indices, p.loop_indices[2]) for p in me.polygons])
    uv = np.empty(len(me.loops) * 2)
    if me.uv_layers:
        me.uv_layers.active.data.foreach_get("uv", uv)
    return P.reshape(-1, 3), F, uv.reshape(-1, 2)[L]


def quadriller():
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.mesh.tris_convert_to_quads(face_threshold=math.radians(50), shape_threshold=math.radians(60), uvs=bool(bpy.context.object.data.uv_layers))
    bpy.ops.object.mode_set(mode="OBJECT")


def normales(P, F):
    a = np.cross(P[F[:, 2]] - P[F[:, 0]], P[F[:, 3]] - P[F[:, 1]])
    a = np.where((F[:, 2] == F[:, 3])[:, None], np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]), a)
    N = np.zeros_like(P)
    for k in range(4):
        np.add.at(N, F[:, k], a)
    return N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)


# ---------------------------------------------------------------- Texture

def etaler(P, N, F, uv, w, h):
    """Position et normale de chaque texel couvert, avec un débord de deux texels."""
    pos, nor, qualite = np.zeros((h, w, 3), "f4"), np.zeros((h, w, 3), "f4"), np.full((h, w), -9.0, "f4")
    U = uv * (w, h)
    for f, u in zip(F, U):
        for tri in ((0, 1, 2), (0, 2, 3)) if f[2] != f[3] else ((0, 1, 2),):
            a, b, c = u[list(tri)]
            det = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1])
            if abs(det) < 1e-7:
                continue
            x0, y0 = np.maximum(np.floor(np.minimum(np.minimum(a, b), c) - 2.5).astype(int), 0)
            x1, y1 = np.minimum(np.ceil(np.maximum(np.maximum(a, b), c) + 2.5).astype(int), (w, h))
            X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
            l1 = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / det
            l2 = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / det
            l0 = 1 - l1 - l2
            # distance signée au bord, en texels
            A = abs(det)
            bord = np.minimum(np.minimum(l0 * A / np.hypot(*(c - b)), l1 * A / np.hypot(*(c - a))), l2 * A / np.hypot(*(b - a)))
            zone = qualite[y0:y1, x0:x1]
            ok = (bord > -2.2) & (np.minimum(bord, 0) > zone)
            if not ok.any():
                continue
            zone[ok] = np.minimum(bord, 0)[ok]
            g = np.clip(np.stack([l0, l1, l2], -1)[ok], 0, None)
            g /= g.sum(1, keepdims=True)
            v = f[list(tri)]
            pos[y0:y1, x0:x1][ok] = g @ P[v]
            nor[y0:y1, x0:x1][ok] = g @ N[v]
    return pos, nor, qualite > -9


def deborder(im, plein, fois=14):
    """Étend les couleurs hors des îlots : les versions réduites de la texture ne bavent pas."""
    im, plein = im.astype("f4"), plein.copy()
    for _ in range(fois):
        s, n = np.zeros_like(im), np.zeros(plein.shape, "f4")
        for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            r = np.roll(plein, (dy, dx), (0, 1))
            s += np.roll(im, (dy, dx), (0, 1)) * r[..., None]
            n += r
        neuf = ~plein & (n > 0)
        im[neuf] = s[neuf] / n[neuf][:, None]
        plein |= neuf
    return im


# ---------------------------------------------------------------- Assemblage

def sculpter(nom):
    m = MONSTRES[nom]
    debut = time.time()

    def dire(*a):
        print(f"{nom} {time.time() - debut:5.1f}s", *a, flush=True)
    f = Forme(m["qui"], m.get("variante", 0))
    V, n = f.volume(*m["boite"], m["maille"])
    g = openvdb.FloatGrid(1.0)
    g.copyFromArray(np.clip(V, -3 * m["maille"], 3 * m["maille"]))
    P, _, F = g.convertToPolygons(0.0, 0.0)
    P, F = np.asarray(P) * m["maille"] + np.array(m["boite"][0]), np.asarray(F)
    c, a = P[F].mean(1)[::50], np.cross(P[F[:, 2]] - P[F[:, 0]], P[F[:, 3]] - P[F[:, 1]])[::50]
    if (f.distance(c + a / np.maximum(np.linalg.norm(a, axis=1, keepdims=True), 1e-9) * m["maille"] * .6)[0] > 0).mean() < .5:
        F = F[:, ::-1]
    # On ne garde que ce qui se voit : les miettes disparaissent.
    pere = np.arange(len(P))
    while True:
        bas = np.minimum.reduce([pere[F[:, i]] for i in range(4)])
        neuf = pere.copy()
        for i in range(4):
            np.minimum.at(neuf, F[:, i], bas)
        neuf = neuf[neuf]
        if (neuf == pere).all():
            break
        pere = neuf
    ident, compte = np.unique(pere, return_counts=True)
    garde = np.isin(pere, ident[compte > 90])
    F = F[garde[F].all(1)]
    v, F = np.unique(F, return_inverse=True)
    P, F = P[v], F.reshape(-1, 4)
    dire(n, "blocs,", len(F), "faces brutes")
    bpy.ops.wm.read_factory_settings(use_empty=True)
    o = objet(P, F)
    T = (P - m["centre"]) / m["k"]
    visage = np.clip(1.25 - np.linalg.norm((T - (0, -.1, .55)) * (1, .85, 1), axis=1), 0, 1)
    vg = o.vertex_groups.new(name="g")
    for w in range(11):
        i = np.nonzero(np.round(visage * 10) == w)[0]
        vg.add(i.tolist(), 1 - .92 * min(1, w / 6), "REPLACE")
    alleger(o, m["faces"], "g")
    # Dépliage : le visage reçoit plus de texels que le reste
    P, _, _ = lire(o)
    me, k, c = o.data, m["k"], np.array(m["centre"])
    gros = P.copy()
    loin = np.linalg.norm((P - c) / k, axis=1, keepdims=True)
    gros = c + (P - c) * np.where(loin < 1.25, 1.9, 1.9 * 1.25 / np.maximum(loin, 1.25) + (1 - 1.25 / np.maximum(loin, 1.25)))
    me.vertices.foreach_set("co", gros.ravel())
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=math.radians(68), island_margin=.0025, area_weight=.3, correct_aspect=False, scale_to_bounds=False)
    bpy.ops.object.mode_set(mode="OBJECT")
    me.vertices.foreach_set("co", P.ravel())
    me.update()
    copie = o.copy()
    copie.data = me.copy()
    bpy.context.collection.objects.link(copie)
    quadriller()
    P, F, uv = lire(o)
    o.select_set(False)
    bpy.context.view_layer.objects.active = copie
    copie.select_set(True)
    alleger(copie, m["faces"] * .28)
    quadriller()
    Pl, Fl, uvl = lire(copie)
    N, Nl = normales(P, F), normales(Pl, Fl)
    dire(len(F), "faces,", len(Fl), "de loin")
    h = COTE - BANDE
    pos, nor, plein = etaler(P, N, F, uv, COTE, h)
    dire(f"dépliage : {plein.mean():.0%} de l'atlas")
    C, M = f.couleur(pos[plein], nor[plein])
    im, matieres = np.zeros((h, COTE, 3), "f4"), np.zeros((h, COTE), int)
    im[plein], matieres[plein] = np.nan_to_num(C), M
    im = deborder(im, plein)
    mat, matl = f.distance(P)[1], f.distance(Pl)[1]
    matf = f.distance(P[F].mean(1))[1]
    f.fermer()
    dire("couleurs")

    os = squelette(m)
    noms = [n for n, *_ in os]
    B = matrices(os)
    # Accessoires, dans la bande du bas
    cr = K.Creature(nom, m["graine"])
    cr.cote, cr.hauteur = COTE, BANDE
    for n, parent, pivot, _ in os:
        cr.os(n, parent, pivot)
    by, (ty, tz) = m["os"][0], m["os"][1]
    pivot = np.array(next(p for n, _, p, _ in os if n == "machoire"))
    R = rotation((.58 * m["haut"], 0, 0))
    cr.J = lambda p: R.T @ (np.asarray(p) - pivot)
    m["extra"](cr, A.Tete(m["k"], m["centre"], (0, ty, tz)), m["k"])
    for n, parent, p, _ in cr.os_[len(os):]:
        os.append((n, parent, p, (0, 0, 0)))
    noms, B = [n for n, *_ in os], matrices(os)
    res, rects = 26.0, None
    while rects is None:
        res *= .96
        rects = cr._placer(res)
    bande, lueur = np.zeros((BANDE, COTE, 4), np.uint8), np.zeros((COTE, COTE, 3), np.uint8)
    for x, y, w, hh, i in rects.values():
        s = cr.surfaces[i]
        t = cr._peindre(s, w, hh)
        zone = (slice(y - K.MARGE, y + hh + K.MARGE), slice(x - K.MARGE, x + w + K.MARGE))
        bande[zone] = t
        if s["mat"] in K.LUMINEUX:
            lueur[h:][zone] = t[..., :3]
    vide = bande[..., 3] == 0
    fond = deborder(bande[..., :3], ~vide, 6)
    decoupe = np.where(vide & ~np.any([s["alpha"] is not None and s["os"] == "cape" for s in cr.surfaces]), 255, bande[..., 3])
    atlas = np.zeros((COTE, COTE, 4), np.uint8)
    atlas[:h, :, :3], atlas[:h, :, 3] = np.clip(im * 255, 0, 255), 255
    atlas[h:, :, :3], atlas[h:, :, 3] = fond, decoupe
    oeil = matieres == OEIL
    if m["qui"] != 0:
        lueur[:h][oeil] = np.clip(im[oeil] * (150 if m["qui"] in (3, 4) else 215), 0, 255)
    sortie = K.SORTIE
    Image.fromarray(atlas).save(sortie / f"textures/entity/{nom}.png", optimize=True)
    Image.fromarray(lueur).resize((COTE // 2, COTE // 2), Image.BOX).save(sortie / f"textures/entity/{nom}_yeux.png", optimize=True)
    dire(f"accessoires : {len(cr.surfaces)} surfaces, {res:.1f} texels par unité")

    def corps(P, N, F, uv, mat):
        """Un sommet par coin de couture ; repère du jeu, en blocs."""
        W = poids(m, P, mat, [n for n in noms if n in SOUPLES])
        idx = np.array([noms.index(n) for n in noms if n in SOUPLES])
        # Des dents qui se touchent dans la pose sculptée ne doivent pas s'étirer quand la bouche s'ouvre.
        w = W[:, [n for n in noms if n in SOUPLES].index("machoire")][F]
        colle = np.isin(mat[F], (DENT, GENCIVE, LANGUE)).any(1) & (np.ptp(w, 1) > .35)
        F, uv = F[~colle], uv[~colle]
        I, W = quatre(W)
        Q = np.c_[P[:, 0], 24 - P[:, 1], -P[:, 2]] / 16
        G = np.c_[N[:, 0], -N[:, 1], -N[:, 2]]
        cle = np.c_[F.ravel(), np.round(uv.reshape(-1, 2) * COTE * 8)]
        _, premier, inv = np.unique(cle, axis=0, return_index=True, return_inverse=True)
        s = F.ravel()[premier]
        U = uv.reshape(-1, 2)[premier] * (1, h / COTE)
        return np.c_[Q[s], G[s], U, idx[I[s]], W[s]], inv.reshape(-1, 4)

    def extras(loin, lumineux=False):
        S, G, base = [], [], 0
        for i, s in enumerate(cr.surfaces):
            if lumineux and s["mat"] not in K.LUMINEUX:
                continue
            x, y, w, hh, _ = rects[s["partage"] or i]
            a, b = s["P"].shape[:2]
            Vv, Uu = np.meshgrid(np.linspace(0, 1, a), np.linspace(0, 1, b), indexing="ij")
            Mo = B[s["os"]]
            X = (s["P"].reshape(-1, 3) @ Mo[:3, :3].T + Mo[:3, 3]) / 16
            Y = s["N"].reshape(-1, 3) @ Mo[:3, :3].T
            j = np.full((a * b, 4), noms.index(s["os"]))
            q = np.tile([1.0, 0, 0, 0], (a * b, 1))
            t = np.c_[X, Y, ((x + Uu * w) / COTE).ravel(), ((h + y + Vv * hh) / COTE).ravel(), j, q]
            k = np.arange(a * b).reshape(a, b)
            fine = a <= 5 and b <= 5
            if loin:
                k = k[::a - 1] if fine else k[K.pas(a)][:, K.pas(b)]
            g = K.quads(k)
            utiles, g = np.unique(g, return_inverse=True)
            S.append(t[utiles])
            G.append(g.reshape(-1, 4) + base)
            base += len(utiles)
        return (np.concatenate(S), np.concatenate(G)) if S else (np.zeros((0, 16)), np.zeros((0, 4), int))

    def joindre(a, b):
        return np.concatenate([a[0], b[0]]), np.concatenate([a[1], b[1] + len(a[0])])
    listes = [joindre(corps(P, N, F, uv, mat), extras(False)), joindre(corps(Pl, Nl, Fl, uvl, matl), extras(True))]
    yeux = matf == OEIL
    if m["qui"] != 0 and yeux.any():
        s, g = corps(P, N, F[yeux], uv[yeux], mat)
        listes.append(joindre((s, g), extras(False, True)))
    else:
        listes.append(extras(False, True))

    def chaine(t):
        b = t.encode()
        return struct.pack(">H", len(b)) + b
    b = bytearray(struct.pack(">ii", -2, len(os)))
    for n, parent, pivot, pose in os:
        b += chaine(n) + chaine(parent) + struct.pack(">6f", *pivot, *pose)
    for s, g in listes:
        # 8 réels, puis quatre os et quatre parts sur un octet chacun
        parts = np.round(s[:, 12:16] * 255).astype(int)
        parts[:, 0] += 255 - parts.sum(1)
        b += struct.pack(">i", len(s)) + b"".join(x + y for x, y in zip(
            (l.tobytes() for l in s[:, :8].astype(">f4")), (l.tobytes() for l in np.c_[s[:, 8:12].astype(int), parts].astype(np.uint8))))
        b += struct.pack(">i", len(g)) + g.astype(">i4").tobytes()
    (sortie / f"maillages/{nom}.bin").write_bytes(b)
    dire("faces :", " / ".join(str(len(g)) for _, g in listes), f"; {len(b) >> 10} Ko")


SOUPLES = {n + s for n in ("bras_", "avant_bras_", "main_", "cuisse_", "tibia_", "pied_") for s in ("droit", "gauche")} | {"bassin", "torse", "tete", "machoire"}

if __name__ == "__main__":
    for nom in sys.argv[1:] or MONSTRES:
        sculpter(nom)
