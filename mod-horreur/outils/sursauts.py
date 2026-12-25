"""Les sons des jumpscares, calés sur Sursaut.java. Usage : python3 outils/sursauts.py [numéros] [bref]

0 à 0,42 s : trois battements, il approche. Un vide. 0,5 s : il hurle. 1,8 s : coupé net, les oreilles sifflent. 2,5 s : il est encore là.
À lancer après sons.py et voix.py : les cris des créatures sont repris de leurs voix.
"""
import sys

import numpy as np

from musiques import archets, chuchoter, creature, cri_archets, griffer, hurler
from sons import F, ecrire, filtre, glisser, poser, reverberer, temps

# Cri de la créature, sa vitesse, hauteur du hurlement, ce qu'elle souffle à la fin
QUI = (("guetteur_cri0", 0.9, 560, "je te vois"), ("hurlement_noel0", 0.9, 330, "tu n'as pas été sage"), ("krampus_cri0", 0.85, 430, "viens dans mon sac"),
       ("lutin_cri0", 0.95, 880, "encore"), ("mere_cri0", 0.92, 720, "mon petit"), ("noyee_cri0", 0.88, 640, "j'ai froid"))
CHOC, COUPE, RETOUR = 0.5, 1.8, 2.5


def coup(force, r):
    t = temps(1.6)
    x = glisser(29 + 95 * np.exp(-t * 17)) * np.exp(-t * 2.6) * 1.4 + filtre(r.normal(size=len(t)), 300, 9000) * np.exp(-t * 11) * 1.5
    return np.tanh(x * 1.6) * force


def sursaut(numero):
    r = np.random.default_rng(300 + numero)
    nom, vitesse, hauteur, phrase = QUI[numero]
    voix = creature(nom, vitesse)
    x = np.zeros(int(5.6 * F))
    for i, quand in enumerate((0.03, 0.17, 0.31)):
        t = temps(0.12)
        poser(x, glisser(48 + 60 * np.exp(-t * 40)) * np.exp(-t * 22) * (0.3 + 0.14 * i), quand)
    avant = creature(nom, 1.5)[::-1][-int(0.41 * F):]
    poser(x, avant * np.linspace(0, 1, len(avant)) ** 2.5 * 0.5, 0.01)
    # Le cri : la créature, son double plus grave, et une gorge humaine par-dessus.
    cri = np.zeros(int((COUPE - CHOC) * F))
    poser(cri, coup(0.8, r), 0)
    poser(cri, voix * 1.0, 0)
    poser(cri, creature(nom, vitesse * 0.58) * 0.6, 0.02)
    poser(cri, hurler(r, hauteur, 1.9) * 0.55, 0.01)
    poser(cri, hurler(r, hauteur * 1.46, 1.7) * 0.28, 0.05)
    poser(cri, np.tanh(archets([27, 28, 33.5, 34.6], 1.3, r, 3, 17, 7000)) * 0.3, 0)
    for quand in (0, 0.3, 0.62, 0.65, 0.97):
        poser(cri, cri_archets(r, 30 + r.uniform(-2, 4), 0.45) * 0.45, quand)
    for quand in (0.3, 0.65, 1.0):  # l'image saute
        poser(cri, filtre(r.normal(size=int(0.05 * F)), 900, 9000) * 0.5, quand)
    poser(x, np.tanh(cri * 1.5), CHOC)
    x = np.tanh(x * 1.2)
    # Coupé net. Il ne reste que l'écho d'une pièce vide, et un sifflement.
    echo = np.zeros_like(x)
    poser(echo, x[int(CHOC * F):int(COUPE * F)], CHOC)
    x = x + (reverberer(echo, 2.6, 0.5, 2200) - echo) * 0.22 * (np.arange(len(x)) > CHOC * F)
    t = temps(3.4)
    poser(x, glisser(6100 + 0 * t) * np.exp(-t * 1.3) * 0.05 + glisser(41 + 0 * t) * np.exp(-t * 0.8) * 0.16, COUPE)
    # On croit que c'est fini.
    poser(x, coup(0.32, r), RETOUR)
    poser(x, griffer(r, 0.7) * 0.10, RETOUR)
    poser(x, chuchoter(phrase, 105, 20) * 0.55, RETOUR + 0.05)
    fin = np.arange(len(x)) / F
    x *= 1 - ((fin > 0.425) & (fin < CHOC - 0.002))  # le vide d'avant le choc
    return x * np.minimum(1, (fin[-1] - fin) / 1.0)


def bref():
    """Quand un monstre arrive : il fixe, un battement, il crie, c'est fini."""
    r = np.random.default_rng(77)
    x = np.zeros(int(1.5 * F))
    poser(x, coup(0.35, r), 0.05)
    poser(x, griffer(r, 0.3) * 0.12, 0.05)
    cri = np.zeros(int(0.42 * F))
    poser(cri, coup(0.6, r), 0)
    poser(cri, hurler(r, 690, 0.9) * 0.6, 0)
    poser(cri, cri_archets(r, 31, 0.5) * 0.7, 0)
    poser(x, np.tanh(cri * 1.4), 0.3)
    return reverberer(x, 1.2, 0.2, 4000)


if __name__ == "__main__":
    choix = sys.argv[1:] or ["0", "1", "2", "3", "4", "5", "bref"]
    for c in choix:
        ecrire("sursaut_bref" if c == "bref" else f"sursaut{c}", bref() if c == "bref" else sursaut(int(c)), 0.8 if c == "bref" else 0.68)
