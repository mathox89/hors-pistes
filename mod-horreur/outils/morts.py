"""Les sons des écrans de mort, calés sur Mort.java. Usage : python3 outils/morts.py [visage gel tombe liste camera]"""
import sys

import numpy as np

from musiques import chuchoter, creature, griffer, nappe
from sons import F, ecrire, filtre, glisser, poser, reverberer, temps, vent_hurlant

DUREE = 11.0


def vide(r, force=0.05):
    """Une pièce vide, très basse."""
    t = temps(DUREE)
    return filtre(r.normal(size=len(t)), 25, 110) * force + np.sin(2 * np.pi * 38 * t) * force * 0.5 * (0.7 + 0.3 * np.sin(2 * np.pi * 0.13 * t))


def battement(force):
    t = temps(0.5)
    a = glisser(44 + 50 * np.exp(-t * 34)) * np.exp(-t * 13)
    x = np.zeros(int(0.9 * F))
    poser(x, a * force, 0)
    poser(x, a * force * 0.62, 0.21)
    return x


def souffle(r, duree, bas, haut, force):
    t = temps(duree)
    f = np.sin(np.pi * np.clip(t / duree, 0, 1)) ** 1.6
    return filtre(r.normal(size=len(t)), bas, haut) * f * force


def visage(r):
    x = vide(r)
    for i, quand in enumerate((0.05, 1.05, 2.25, 3.8, 5.9)):
        poser(x, battement(0.55 * 0.82 ** i), quand)
    poser(x, nappe([26, 27, 33], 9, 0.35, 2.5, 0.006, 3) * 0.16, 0.6)
    for quand in (1.7, 4.4, 7.4):
        poser(x, souffle(r, 1.4, 180, 900, 0.16), quand)
        poser(x, souffle(r, 1.7, 120, 520, 0.20), quand + 1.45)
    poser(x, griffer(r, 1.6) * 0.05, 5.6)
    return reverberer(x, 2.2, 0.25, 2600)


def gel(r):
    x = vide(r, 0.03)
    v = vent_hurlant()[:int(DUREE * F)]
    poser(x, v / np.abs(v).max() * 0.22, 0)
    # Trois respirations, puis plus aucune.
    for i in range(3):
        quand = 0.3 + i * (1.25 + 0.25 * i)
        poser(x, souffle(r, 0.42, 900, 4200, 0.13 * (1 - 0.2 * i)), max(0, quand - 0.4))
        poser(x, souffle(r, 0.95, 350, 2300, 0.30 * (1 - 0.25 * i)), quand)
    # La glace qui prend : des centaines de petits claquements, serrés puis rares.
    for quand in np.sort(0.2 + 6.8 * r.random(420) ** 1.3):
        t = temps(0.035)
        haut = r.uniform(1800, 7500)
        poser(x, np.sin(2 * np.pi * haut * t) * np.exp(-t * r.uniform(150, 420)) * r.uniform(0.01, 0.07), quand)
    for quand in (0.9, 2.1, 3.0, 4.6, 6.2):
        t = temps(0.7)
        poser(x, (glisser(420 + 900 * np.exp(-t * 26)) * np.exp(-t * 9) + filtre(r.normal(size=len(t)), 1500, 8000) * np.exp(-t * 55) * 0.8) * r.uniform(0.07, 0.13), quand)
    for i, quand in enumerate((0.1, 1.2, 2.6, 4.5)):
        poser(x, battement(0.38 * 0.75 ** i), quand)
    return reverberer(x, 1.8, 0.22, 5000)


def tombe(r):
    x = vide(r, 0.03)
    v = vent_hurlant()[:int(DUREE * F)]
    poser(x, v / np.abs(v).max() * 0.20, 0)
    for quand, force in ((0.35, 1), (3.6, 0.8), (6.9, 0.65)):
        t = temps(4.2)
        son = sum(np.sin(2 * np.pi * 131 * k * t + r.uniform(0, 6)) * a * np.exp(-t * d)
                  for k, a, d in ((0.5, 0.6, 0.55), (1, 1, 0.9), (1.19, 0.65, 1.3), (1.5, 0.45, 1.7), (2, 0.6, 2.2), (2.66, 0.35, 3.4), (4.1, 0.2, 6)))
        poser(x, son * 0.16 * force * np.minimum(1, t / 0.004), quand)
    # Des pas dans la neige, puis un corbeau.
    for quand in (5.0, 5.75, 6.5):
        t = temps(0.32)
        poser(x, filtre(r.normal(size=len(t)), 500, 3600) * np.exp(-((t - 0.11) / 0.075) ** 2) * 0.09, quand)
    for quand in (2.3, 2.75):
        t = temps(0.34)
        h = 620 - 170 * t / 0.34
        cri = np.tanh(glisser(h) * 2.2 + glisser(h * 2.03) * 1.2) * (0.6 + 0.4 * np.sin(2 * np.pi * 68 * t))
        poser(x, filtre(cri, 700, 3200) * np.sin(np.pi * t / 0.34) ** 0.7 * 0.09, quand)
    return reverberer(x, 3.0, 0.32, 3200)


def liste(r):
    x = vide(r, 0.03)
    t = temps(DUREE)
    # Le feu crépite, l'horloge avance.
    for quand in r.random(75) * (DUREE - 0.2):
        u = temps(0.03)
        poser(x, filtre(r.normal(size=len(u)), 900, 6000) * np.exp(-u * 260) * r.uniform(0.02, 0.14), quand)
    x += filtre(r.normal(size=len(t)), 70, 260) * 0.035
    for i in range(int(DUREE)):
        u = temps(0.05)
        poser(x, np.sin(2 * np.pi * (1900 if i % 2 else 1500) * u) * np.exp(-u * 130) * 0.05, i + 0.4)

    def gratter(duree, traits, force):
        u = temps(duree)
        e = np.abs(np.sin(np.pi * traits * u / duree + 0.7 * np.sin(u * 9))) ** 0.6
        return filtre(r.normal(size=len(u)), 1700, 7200) * e * force * np.minimum(1, np.minimum(u, duree - u) / 0.02)

    poser(x, gratter(1.3, 11, 0.17), 1.0)
    # Le trait : la plume déchire presque le papier.
    poser(x, gratter(0.32, 1, 0.75), 2.68)
    u = temps(1.6)
    poser(x, (glisser(34 + 70 * np.exp(-u * 15)) * np.exp(-u * 3)) * 0.75, 2.72)
    for quand in (3.9, 4.8, 6.4):
        u = temps(0.16)
        poser(x, glisser(520 + 900 * u / 0.16) * np.exp(-u * 32) * 0.10, quand)
    rire = creature("rire_noel0", 0.72)
    poser(x, filtre(rire, 60, 1500) * 0.30, 4.0)
    return reverberer(x, 1.3, 0.20, 3600)


def camera(r):
    t = temps(DUREE)
    x = np.sin(2 * np.pi * 50 * t) * 0.02 + np.sin(2 * np.pi * 100 * t) * 0.012 + filtre(r.normal(size=len(t)), 1500, 7000) * 0.010
    choc = temps(0.5)
    poser(x, (glisser(60 + 120 * np.exp(-choc * 30)) * np.exp(-choc * 11) + filtre(r.normal(size=len(choc)), 400, 5000) * np.exp(-choc * 28)) * 0.7, 0.72)
    poser(x, filtre(r.normal(size=len(choc)), 600, 4500) * np.exp(-choc * 24) * 0.3, 0.98)
    # La bande ralentit sous les doigts.
    u = temps(1.4)
    poser(x, np.tanh(glisser(260 * np.exp(-u * 1.3) + 14 * np.sin(u * 40)) * 2) * 0.07 * np.minimum(1, u / 0.2), 0.3)
    neige = filtre(r.normal(size=len(t)), 300, 9000)
    x += neige * (np.clip((t - 1.2) / 0.5, 0, 1) * np.clip((3.3 - t) / 0.4, 0, 1) * 0.30 + np.clip((t - 3.2) / 0.3, 0, 1) * 0.022)
    voix = creature("guetteur_murmure0", 0.6)
    poser(x, np.tanh(filtre(voix, 250, 2600) * 2.5) * 0.30, 1.75)
    clic = temps(0.06)
    poser(x, filtre(r.normal(size=len(clic)), 500, 5000) * np.exp(-clic * 90) * 0.7, 3.12)
    poser(x, np.tanh(filtre(chuchoter("je l'ai trouvé", 95, 18), 300, 2800) * 3) * 0.16, 5.6)
    return x


if __name__ == "__main__":
    for i, nom in enumerate(("visage", "gel", "tombe", "liste", "camera")):
        if len(sys.argv) < 2 or nom in sys.argv[1:]:
            son = globals()[nom](np.random.default_rng(800 + i))[:int(DUREE * F)]
            fin = np.arange(len(son)) / F
            ecrire("mort_" + nom, son * np.minimum(1, (fin[-1] - fin) / 2.0), 0.7)
