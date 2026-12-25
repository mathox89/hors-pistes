"""Musiques de fond de la partie : trois airs pour le jour, trois pour la nuit et les grottes, un pour la poursuite.

Airs traditionnels du domaine public, ou composés ici. Tout est synthétisé. Usage : python3 outils/musiques.py [nom...]
"""
import json
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import sons
from sons import F, SORTIE, bosse, filtre, glisser, poser, reverberer, temps

NOTES = {"C": 0, "D": 2, "E": 4, "F": 5, "f": 17, "G": 7, "A": 9, "B": 11, "c": 12, "d": 14, "e": 16, "g": 19, "a": 21,
         "S": 8, "s": 18, "R": 6, "g,": -5, "b,": -1}  # S sol dièse, R fa dièse, s fa dièse aigu
DO = 261.63


def hz(n):
    return DO * 2 ** (n / 12)


def lire(chant):
    """« C1.5 D.5 » : suite de (demi-tons ou None pour un silence, durée en noires)."""
    suite = []
    for mot in chant.split():
        nom = mot.rstrip("0123456789.")
        suite.append((None if nom == "r" else NOTES[nom], float(mot[len(nom):])))
    return suite


def piano(n, duree, force, faux=0.0):
    t = temps(min(6, duree + 2.2))
    f = hz(n + faux)
    x = sum(a * np.sin(2 * np.pi * f * k * np.sqrt(1 + 0.0004 * k * k) * t + k) * np.exp(-t * (0.55 + 0.42 * k) * (f / 262) ** 0.35)
            for k, a in ((1, 1), (2, 0.55), (3, 0.28), (4, 0.16), (5, 0.09), (6, 0.05), (7, 0.03)) if f * k < 9000)
    x *= np.minimum(1, t / 0.004) * np.where(t > duree, np.exp(-(t - duree) * 3.5), 1)
    return x * force


def harpe(n, force):
    t = temps(3.4)
    f = hz(n)
    return force * np.minimum(1, t / 0.002) * sum(a * np.sin(2 * np.pi * f * k * t) * np.exp(-t * (1.1 + 0.9 * k)) for k, a in ((1, 1), (2, 0.42), (3, 0.24), (4, 0.1), (5, 0.06)))


def cloche(n, force):
    t = temps(2.6)
    f = hz(n)
    return force * np.minimum(1, t / 0.002) * sum(a * np.sin(2 * np.pi * f * r * t) * np.exp(-t * d) for r, a, d in ((1, 1, 1.9), (2.76, 0.35, 3.4), (5.4, 0.14, 6), (2, 0.2, 3)))


def nappe(notes, duree, couleur, attaque=1.2, flou=0.004, graine=0):
    """Ensemble de cordes : dents de scie désaccordées, adoucies."""
    r = np.random.default_rng(graine)
    t = temps(duree)
    x = np.zeros(len(t))
    for n in notes:
        for _ in range(4):
            vib = 1 + 0.0025 * np.sin(2 * np.pi * r.uniform(4.2, 5.6) * t + r.uniform(0, 6))
            x += 2 * ((np.cumsum(hz(n) * (1 + r.normal(0, flou)) * vib) / F + r.uniform()) % 1) - 1
    x = filtre(x, 60, couleur) / (4 * len(notes)) ** 0.5
    return x * np.minimum(1, t / attaque) * np.minimum(1, (t[-1] - t) / attaque)


def chorale(notes, duree, graine, sombre=True):
    """Des voix sans paroles : souffle, vibrato lent et bouche presque fermée."""
    r = np.random.default_rng(graine)
    t = temps(duree)
    x = np.zeros(len(t))
    for n in notes:
        for _ in range(3):
            derive = np.interp(t, np.linspace(0, duree, 9), r.normal(0, 0.006, 9))
            h = hz(n) * (1 + derive + 0.006 * np.sin(2 * np.pi * r.uniform(4.5, 5.8) * t + r.uniform(0, 6)))
            x += 2 * ((np.cumsum(h) / F + r.uniform()) % 1) - 1
    x += r.normal(size=len(t)) * 0.5
    s = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / F)
    bouche = ((380, 70, 1), (760, 90, 0.5), (2500, 200, 0.07)) if sombre else ((620, 90, 1), (1080, 120, 0.6), (2600, 220, 0.12))
    x = np.fft.irfft(s * sum(a / (1 + ((f - c) / l) ** 2) for c, l, a in bouche), len(x))
    return x / x.std() * 0.22 * np.minimum(1, t / (duree * 0.3)) * np.minimum(1, (t[-1] - t) / (duree * 0.35))


def accorder(suite, mesure, choix, debut=0.0):
    """L'accord de {choix} qui convient le mieux à chaque mesure."""
    poids = {}
    joue = debut
    for n, d in suite:
        if n is not None:
            p = poids.setdefault(int(joue // mesure), np.zeros(12))
            p[n % 12] += min(d, mesure - joue % mesure) * (1.6 if joue % mesure == 0 else 1)
        joue += d
    return [max(choix, key=lambda a: sum(poids.get(m, np.zeros(12))[k % 12] for k in a) + 0.1 * (a is choix[0])) for m in range(int(np.ceil(joue / mesure)))]


MAJEUR = ((0, 4, 7), (5, 9, 12), (7, 11, 14), (9, 12, 16))
MINEUR = ((9, 12, 16), (5, 9, 12), (4, 8, 11), (0, 4, 7), (7, 11, 14))
ANGES = "E1 E1 E1 G1 G1.5 F.5 E2 E1 D1 E1 G1 E1.5 D.5 C2 E1 E1 E1 G1 G1.5 F.5 E2 E1 D1 E1 G1 E1.5 D.5 C2 " \
        "G2 A.5 G.5 F.5 E.5 F2 G.5 F.5 E.5 D.5 E2 F.5 E.5 D.5 C.5 D1 g,1 g,2 C1 D1 E1 F1 E2 D2 " \
        "G2 A.5 G.5 F.5 E.5 F2 G.5 F.5 E.5 D.5 E2 F.5 E.5 D.5 C.5 D1 g,1 g,2 C1 D1 E1 F1 E2 D2 C4"
MANCHES = "A1 c2 d1 e1.5 f.5 e1 d2 B1 G1.5 A.5 B1 c2 A1 A1.5 S.5 A1 B2 S1 E2 A1 c2 d1 e1.5 f.5 e1 d2 B1 G1.5 A.5 B1 c1.5 B.5 A1 S1.5 R.5 S1 A3 A3 " \
          "g3 g1.5 s.5 e1 d2 B1 G1.5 A.5 B1 c2 A1 A1.5 S.5 A1 B2 S1 E3 g3 g1.5 s.5 e1 d2 B1 G1.5 A.5 B1 c1.5 B.5 A1 S1.5 R.5 S1 A3 A3"
HOUX = "G1.5 F.5 E1 D1 C1 D1 E1 C1 D.5 E.5 F.5 D.5 E1.5 D.5 C1 b,1 C2 G1.5 F.5 E1 D1 C1 D1 E1 C1 D.5 E.5 F.5 D.5 E1.5 D.5 C1 b,1 C2 " \
       "D1.5 E.5 F1 D1 E1.5 F.5 G1 D1 E.5 R.5 G1 A.5 B.5 c1 B1 A1 G2 G1.5 F.5 E1 D1 C1 D1 E1 C1 A.5 A.5 A.5 A.5 G1.5 F.5 E1 D1 C2"


def jour_veillee(r):
    """« Les anges dans nos campagnes » puis « Greensleeves », à la harpe, près du feu."""
    x = np.zeros(int(190 * F))
    quand = 1.0
    for chant, mesure, choix, noire, leve in ((ANGES, 4, MAJEUR, 0.66, 0), (MANCHES, 3, MINEUR, 0.62, 2)):
        suite = lire(chant)
        accords = accorder(suite, mesure, choix, leve)
        joue = leve
        for n, d in suite:
            poser(x, harpe(n + 12, r.uniform(0.5, 0.65)), quand + joue * noire + r.normal(0, 0.008))
            joue += d
        for m, a in enumerate(accords):
            poser(x, nappe([k - 12 for k in a], mesure * noire + 1.4, 900, 0.8, graine=m) * 0.075, quand + m * mesure * noire)
            for k in range(mesure * 2):
                n = (a[0] - 12, a[2] - 12, a[0], a[1], a[2], a[1], a[0], a[2] - 12)[k % 8]
                poser(x, harpe(n, 0.2 if k else 0.3), quand + (m * mesure + k / 2) * noire + r.normal(0, 0.006))
        quand += joue * noire + 3.5
    return reverberer(x[:int(quand * F)], 2.4, 0.4, 6000)


def jour_neige(r):
    """Composé ici : un piano calme, comme la neige qui tombe sur le village."""
    x = np.zeros(int(150 * F))
    noire = 0.86
    grille = ((0, 4, 7, 11), (9, 12, 16, 19), (5, 9, 12, 16), (7, 11, 14, 17)) * 2 + ((4, 7, 11, 14), (9, 12, 16, 19), (2, 5, 9, 12), (7, 11, 14, 17)) * 2
    motif = ((16, 1.5), (14, 0.5), (11, 1), (7, 1)), ((12, 2), (16, 1), (19, 1)), ((17, 1.5), (16, 0.5), (12, 2)), ((14, 1), (11, 1), (14, 2)), \
            ((19, 1.5), (16, 0.5), (14, 1), (11, 1)), ((12, 1), (14, 1), (16, 2)), ((21, 1.5), (19, 0.5), (17, 1), (16, 1)), ((14, 4),)
    tours = 2
    for tour in range(tours):
        for m, a in enumerate(grille):
            debut = 1 + (tour * len(grille) + m) * 4 * noire
            for k, i in enumerate((0, 2, 3, 1, 2, 3, 1, 2)):
                poser(x, piano(a[i] - 12, noire * 1.5, 0.17 if k else 0.26), debut + k * noire / 2 + r.normal(0, 0.012))
            poser(x, nappe([a[0] - 12, a[2] - 12], 4 * noire + 1.6, 700, 1.2, graine=m) * 0.05, debut)
            joue = 0
            for n, d in motif[m % 8]:
                if tour or m >= 4:
                    poser(x, piano(n + 12 * (m >= 8 and tour == 1 and m % 8 < 4), d * noire, r.uniform(0.36, 0.46)), debut + joue * noire + r.normal(0, 0.014))
                joue += d
    fin = 1 + tours * len(grille) * 4 * noire
    for i, n in enumerate((-12, 0, 7, 11, 16)):
        poser(x, piano(n, 4, 0.3), fin + i * 0.16)
    return reverberer(x[:int((fin + 5) * F)], 2.8, 0.45, 5000)


def jour_marche(r):
    """« Deck the Halls » (air gallois du seizième siècle) : cloches, basse pincée et grelots, pour le marché."""
    x = np.zeros(int(110 * F))
    noire = 0.47
    suite = lire(HOUX)
    accords = accorder(suite, 4, MAJEUR)
    quand = 0.8
    for tour in range(3):
        joue = 0
        for n, d in suite:
            jouer = harpe if tour == 1 else cloche
            poser(x, jouer(n + 12, r.uniform(0.42, 0.55)), quand + joue * noire + r.normal(0, 0.006))
            if tour == 2:
                poser(x, harpe(n, 0.3), quand + joue * noire)
            joue += d
        for m, a in enumerate(accords):
            for k in range(4):
                q = quand + (m * 4 + k) * noire
                poser(x, harpe((a[0] if k % 2 == 0 else a[2] - 12) - 12, 0.42), q)
                if k % 2:
                    for n in a:
                        poser(x, harpe(n, 0.11), q)
                g = filtre(r.normal(size=int(0.12 * F)), 5000, 11000) * np.exp(-temps(0.12) * 34)
                poser(x, g * (0.13 if k % 2 == 0 else 0.08), q)
                poser(x, g * 0.05, q + noire / 2)
        quand += joue * noire + (1.9 if tour < 2 else 0)
    return reverberer(x[:int((quand + 3) * F)], 1.6, 0.3, 6500)


def nuit_berceuse(r):
    """Composé ici : une berceuse au piano désaccordé, où une note sur huit se trompe, au-dessus de cordes qui glissent."""
    x = np.zeros(int(150 * F))
    noire = 0.92
    chant = ((16, 1), (12, 1), (9, 1)), ((11, 2), (8, 1)), ((9, 1), (12, 1), (16, 1)), ((15, 3),), ((17, 1), (14, 1), (9, 1)), ((16, 2), (12, 1)), ((11, 1), (8, 1), (4, 1)), ((9, 3),)
    accords = (9, 12, 16), (4, 8, 11), (9, 12, 16), (3, 6, 9), (2, 5, 9), (9, 12, 16), (4, 8, 11), (9, 12, 16)
    for tour in range(5):
        for m in range(8):
            q = 1.5 + (tour * 8 + m) * 3 * noire * (1 + 0.03 * tour)
            if tour not in (2,):
                joue = 0
                for n, d in chant[m]:
                    faux = r.choice([-1, 1]) if r.uniform() < 0.07 + 0.05 * tour else r.normal(0, 0.12)
                    poser(x, piano(n, d * noire, r.uniform(0.34, 0.46), faux), q + joue * noire + r.normal(0, 0.02))
                    joue += d
            a = accords[m]
            for k in range(3):
                poser(x, piano(a[k] - 24 + 12 * (k > 0), noire, 0.2, r.normal(0, 0.1)), q + k * noire)
            if tour >= 1:
                poser(x, nappe([a[0] - 12, a[1] - 12, a[0] - 12 + 0.5 * (tour - 1)], 3 * noire + 2, 520 + 160 * tour, 1.5, 0.007, m) * (0.05 + 0.025 * tour), q)
    duree = 1.5 + 40 * 3 * noire * 1.12
    for quand in (30, 57, 74, 101):  # au loin, quelque chose crisse
        t = temps(3.5)
        a = t / t[-1]
        poser(x, np.tanh(nappe([31, 32, 37.4], 3.5, 5000, 1.4, 0.02, int(quand)) * 2) * np.sin(np.pi * a) ** 2 * 0.07, quand)
    x = x[:int((duree + 3) * F)]
    t = np.arange(len(x)) / F
    vitesse = 1 + 0.007 * np.sin(2 * np.pi * 0.31 * t) + 0.004 * np.sin(2 * np.pi * 1.7 * t)
    return reverberer(np.interp(np.cumsum(vitesse) / F, t, x), 3.4, 0.7, 2800)


def nuit_choeur(r):
    """« Greensleeves », très lent, chanté par des voix d'enfants qui ne sont plus là ; un glas sonne dessous."""
    noire = 1.02
    suite = lire(MANCHES)
    x = np.zeros(int(130 * F))
    joue = 2
    for i, (n, d) in enumerate(suite):
        poser(x, chorale([n, n + (0 if i % 7 else 12)], d * noire + 1.3, i, i % 3 != 0) * 0.8, 1 + joue * noire)
        joue += d
        if 1 + joue * noire > 118:
            break
    for m, a in enumerate(accorder(suite, 3, MINEUR, 2)):
        q = 1 + m * 3 * noire
        if q > 115:
            break
        poser(x, chorale([a[0] - 24, a[2] - 24], 3 * noire + 2, 500 + m) * 0.75, q)
        if m % 4 == 0:
            t = temps(6)
            poser(x, sum(k * np.sin(2 * np.pi * 110 * f * t) * np.exp(-t * d) for f, k, d in ((0.5, 0.7, 0.45), (1, 1, 0.6), (1.19, 0.7, 0.9), (2, 0.4, 1.4), (2.74, 0.25, 2))) * 0.2, q)
    x = x[:int(122 * F)]
    t = np.arange(len(x)) / F
    vent = filtre(r.normal(size=len(x)), 200, 800)
    x += vent / vent.std() * 0.035 * (1 + 0.8 * np.sin(2 * np.pi * t / 17))
    return reverberer(x, 4.5, 0.9, 3200) * np.minimum(1, (122 - t) / 5)


def nuit_profondeurs(r):
    """Composé ici : ni air ni rythme. Un bourdon qui respire, du métal qu'on traîne, des gouttes et un cœur très lent."""
    duree = 125
    t = temps(duree)
    x = np.zeros(len(t))
    for f, a, v in ((36.7, 1, 0.031), (38.9, 0.8, 0.043), (55, 0.5, 0.027), (58.3, 0.4, 0.037), (82.4, 0.22, 0.05), (87.3, 0.2, 0.06), (116.5, 0.1, 0.041)):
        x += a * np.sin(2 * np.pi * f * t + 1.5 * np.sin(2 * np.pi * v * t)) * (0.55 + 0.45 * np.sin(2 * np.pi * v * 1.3 * t + f)) * 0.22
    souffle = filtre(r.normal(size=len(t)), 140, 520)
    x += souffle / souffle.std() * 0.07 * (0.5 + 0.5 * np.sin(2 * np.pi * t / 9.5)) ** 2
    for quand in np.cumsum(r.uniform(9, 16, 8)):  # métal
        if quand < duree - 9:
            u = temps(r.uniform(4, 7))
            a = u / u[-1]
            base = r.uniform(180, 420)
            son = sum(glisser(base * k * (1 + 0.06 * np.sin(2 * np.pi * r.uniform(0.2, 0.7) * u) - 0.1 * a)) / (i + 1) for i, k in enumerate((1, 1.51, 2.37, 3.13, 4.72)))
            poser(x, son * np.sin(np.pi * a) ** 1.6 * (0.7 + 0.3 * np.sin(2 * np.pi * 13 * u)) * 0.045, quand)
    for quand in np.cumsum(r.uniform(2, 7, 30)):  # gouttes
        if quand < duree - 2:
            u = temps(0.4)
            poser(x, glisser(r.uniform(900, 1700) * (1 + 0.5 * np.exp(-u * 60))) * np.exp(-u * 26) * r.uniform(0.05, 0.13), quand)
    for quand in np.arange(20, duree - 8, 2.4):  # cœur
        for retard, k in ((0, 1), (0.32, 0.6)):
            u = temps(0.4)
            poser(x, glisser(38 + 30 * np.exp(-u * 25)) * np.exp(-u * 10) * 0.42 * k * min(1, (quand - 18) / 30), quand + retard)
    for quand in (44, 88):  # quelqu'un fredonne, très loin
        for i, n in enumerate((9, 12, 11, 8, 9)):
            poser(x, chorale([n], 2.6, int(quand) + i) * 0.16, quand + i * 1.7)
    return reverberer(x, 4.5, 0.7, 2600) * np.minimum(1, np.minimum(t / 5, (duree - t) / 5))


def archets(notes, duree, r, monte=0.0, nerf=13.0, aigu=5200):
    """Violons en trémolo serré, chacun à son allure ; {monte} : glissade en demi-tons sur la durée."""
    t = temps(duree)
    a = t / duree
    x = np.zeros(len(t))
    for n in notes:
        for _ in range(3):
            pas = np.arange(0, duree + 0.3, 0.12)
            tremble = np.interp(t, pas, r.normal(0, 0.007, len(pas)))
            h = hz(n + r.normal(0, 0.16)) * 2 ** (monte * a ** 1.5 / 12) * (1 + tremble)
            corde = 2 * ((np.cumsum(h) / F + r.uniform()) % 1) - 1
            allure = nerf * r.uniform(0.85, 1.15) * (1 + 0.12 * np.sin(2 * np.pi * r.uniform(0.2, 0.6) * t))
            coup = np.abs(np.sin(np.pi * np.cumsum(allure) / F + r.uniform(0, 3)))
            x += corde * (0.25 + 0.75 * coup) + r.normal(size=len(t)) * 0.16 * coup
    return filtre(x, 180, aigu) / (3 * len(notes)) ** 0.5


def cri_archets(r, haut, duree):
    """Un coup d'archet qui hurle puis s'affaisse : presque une voix."""
    t = temps(duree)
    a = t / duree
    x = np.zeros(len(t))
    for ecart in (0, 1.05, 6.1, 11.4, 12.6):
        h = hz(haut + ecart + r.normal(0, 0.15)) * (1 + 0.07 * np.exp(-t * 28) - 0.1 * a ** 2 + 0.012 * np.sin(2 * np.pi * 7.5 * t + ecart))
        x += 2 * ((np.cumsum(h) / F + r.uniform()) % 1) - 1
    x = np.tanh(filtre(x + r.normal(size=len(t)) * 0.7, 500, 6500) * 0.9)
    return x * np.minimum(1, t / 0.012) * np.exp(-a * 3.2) * (1 - a)


def poursuite(r):
    """Composé ici : il est derrière toi. Aucune mesure : un cœur qui s'emballe, des archets qui hurlent, un souffle dans la nuque."""
    duree = 64
    x = np.zeros(int((duree + 6) * F))
    # Le fond : un amas grave qui gronde et ne se pose jamais.
    for k in range(8):
        poser(x, nappe([-27, -26, -20.6, -15], 11, 420, 2.6, 0.012, 40 + k) * (0.07 + 0.07 * (k % 2)), k * 8)
    # Le cœur, par vagues : il s'emballe, puis manque un battement.
    q = 0.3
    while q < duree - 0.8:
        vague = (q % 16) / 16
        for retard, k in ((0, 1), (0.17 - 0.04 * vague, 0.65)):
            t = temps(0.4)
            poser(x, glisser(41 + 34 * np.exp(-t * 26)) * np.exp(-t * 12) * k * (0.3 + 0.35 * vague), q + retard)
        q += (0.78 - 0.36 * vague) * r.uniform(0.96, 1.05) + (0.5 if vague > 0.95 else 0)
    # Quatre montées de seize secondes, chacune plus haute, coupées net.
    for k in range(4):
        d = 14.2
        t = temps(d)
        a = t / d
        bas = 9 + 2 * k
        monte = archets([bas, bas + 1, bas + 2.1, bas + 6], d, r, 7 + 2 * k, 11 + k, 4200 + 500 * k)
        poser(x, monte * (0.025 + 0.42 * a ** 2.4) * np.minimum(1, (d - t) / 0.05), k * 16 + 0.8)
        # des voix montent avec elles
        if k % 2:
            u = temps(8)
            voix = sum(2 * ((np.cumsum(hz(n) * 2 ** (9 * (u / 8) ** 2 / 12) * (1 + 0.012 * np.sin(2 * np.pi * v * u))) / F) % 1) - 1 for n, v in ((9, 5.1), (10, 5.7), (15.3, 4.6), (21, 6.1)))
            f = np.fft.rfftfreq(len(u), 1 / F)
            voix = np.fft.irfft(np.fft.rfft(voix) * sum(p / (1 + ((f - c) / l) ** 2) for c, l, p in ((700, 110, 1), (1150, 140, 0.7), (2700, 250, 0.2))), len(u))
            poser(x, voix / voix.std() * 0.2 * (u / 8) ** 2 * np.minimum(1, (8 - u) / 0.08), k * 16 + 7)
        # Au sommet : des coups d'archet, jamais réguliers.
        q = k * 16 + 14.9
        for i in range(4 + k % 3):
            poser(x, cri_archets(r, 26 + r.uniform(-1.5, 3) - 0.7 * i, r.uniform(0.5, 0.95)) * r.uniform(0.75, 1), q)
            q += r.uniform(0.2, 0.55)
        # Et un choc, très grave, comme une porte qu'on enfonce.
        t = temps(3.2)
        choc = glisser(30 + 55 * np.exp(-t * 14)) * np.exp(-t * 2.2) + filtre(r.normal(size=len(t)), 40, 300) * np.exp(-t * 5) * 1.6
        poser(x, np.tanh(choc * 1.5) * 0.9, k * 16 + 14.85)
    # Des coups isolés au milieu, pour qu'on ne s'y attende pas.
    for q in (5.3, 9.1, 9.42, 22.7, 27.2, 37.9, 38.15, 43.6, 53.4, 57.1, 57.5):
        poser(x, cri_archets(r, r.uniform(19, 31), r.uniform(0.5, 1.3)) * r.uniform(0.3, 0.55), q)
    # Le souffle, tout près, de plus en plus court.
    q = 2.0
    while q < duree - 1.5:
        vague = (q % 16) / 16
        for creux, d in ((900, 0.42), (520, 0.6)):
            d *= 1 - 0.4 * vague
            t = temps(d)
            air = filtre(r.normal(size=len(t)), creux * 0.6, creux * 2.6)
            poser(x, air / air.std() * np.sin(np.pi * t / d) ** 1.5 * (0.7 + 0.3 * np.sin(2 * np.pi * 31 * t)) * 0.085, q)
            q += d + 0.07
        q += (0.5 - 0.35 * vague) * r.uniform(0.7, 1.3)
    # La boîte à musique du début, faussée, qui se souvient de « Vive le vent ».
    for depart in (17.6, 49.4):
        q = depart
        for n in (4, 4, 4, 4, 4, 4, 4, 7, 0):
            poser(x, cloche(n - 1 + 12 + r.normal(0, 0.35), 0.12), q)
            q += r.uniform(0.42, 0.66)
    # La fin recouvre le début : la boucle ne s'entend pas.
    x = reverberer(x, 2.6, 0.38, 4500)
    n = int(duree * F)
    queue = x[n:n + int(5.5 * F)]
    x = x[:n]
    x[:len(queue)] += queue
    # On entre sur un sommet : le cri tombe au moment où la créature charge.
    return np.tanh(np.roll(x, -int(14.75 * F)) * 1.1)


MORCEAUX = {"jour_veillee": jour_veillee, "jour_neige": jour_neige, "jour_marche": jour_marche,
            "nuit_berceuse": nuit_berceuse, "nuit_choeur": nuit_choeur, "nuit_profondeurs": nuit_profondeurs, "poursuite": poursuite}
# Même force à l'oreille que les deux premiers airs ; la poursuite passe devant.
VOLUMES = {"poursuite": 0.5}


def ecrire(nom):
    x = MORCEAUX[nom](np.random.default_rng(1000 + len(nom)))
    x = filtre(x, 35, 12000)
    niveau = 0.105 / x.std()
    x = np.tanh(x * niveau * 1.0 / 0.9) * 0.9
    if nom != "poursuite":
        bord = np.arange(len(x)) / F
        x *= np.minimum(1, np.minimum(bord / 0.05, bord[::-1] / 1.5))
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(F), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact",
                    "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "3", str(SORTIE / f"sounds/{nom}.ogg")], input=(x * 32767).astype("<i2").tobytes(), check=True)
    return nom, len(x) / F, float(np.abs(x).max())


if __name__ == "__main__":
    with ProcessPoolExecutor(4) as p:
        for nom, duree, crete in p.map(ecrire, sys.argv[1:] or MORCEAUX):
            print(f"{nom:18} {duree:6.1f} s  crête {crete:.2f}")
    fichier = SORTIE / "sounds.json"
    declares = json.loads(fichier.read_text())
    for nom in MORCEAUX:
        declares[nom] = {"sounds": [{"name": f"guetteur:{nom}", "stream": True, "volume": VOLUMES.get(nom, 0.3)}]}
    fichier.write_text(json.dumps(declares, indent=2) + "\n")
