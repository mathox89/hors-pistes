"""Voix des créatures : une voix humaine (modèle Piper « joe », CC0) que l'on rend plus grave, plus aiguë ou murmurée.

    npm pack vowel-lab-voices-float          # contient package/float.onnx (CC0-1.0)
    pip install onnxruntime pyworld numpy scipy piper-tts "setuptools<81"
    python outils/voix.py chemin/float.onnx

Il faut aussi ffmpeg. Le modèle tire au hasard ses intonations : chaque passage donne des prises un peu différentes.
"""
import sys

import numpy as np
import onnxruntime
import pyworld
from piper_tts.phoneme_ids import DEFAULT_PHONEME_ID_MAP as NUMEROS
from scipy.signal import resample_poly

from sons import F, ecrire, filtre, poser, reverberer, sursaut, temps

FM = 22050
PAS = 0.005
rng = np.random.default_rng(12)
modele = None


def dire(phonemes, lenteur=1.0, vie=0.75):
    """Fait parler le modèle ; {vie} dose l'irrégularité de la voix."""
    ids = [1, 0]
    for p in phonemes:
        ids += [NUMEROS[p][0], 0]
    ids.append(2)
    x = modele.run(None, {"input": np.array([ids], np.int64), "input_lengths": np.array([len(ids)], np.int64),
                          "scales": np.array([vie, lenteur, 0.8], np.float32)})[0].squeeze().astype(np.float64)
    actif = np.flatnonzero(np.abs(x) > 0.015 * np.abs(x).max())
    return x[max(0, actif[0] - 600):actif[-1] + 2500]


def analyser(x):
    f0, t = pyworld.harvest(x, FM, f0_floor=55, f0_ceil=420, frame_period=PAS * 1000)
    f0 = pyworld.stonemask(x, f0, t, FM)
    return f0, pyworld.cheaptrick(x, f0, t, FM), pyworld.d4c(x, f0, t, FM)


def refaire(f0, timbre, souffle, corps=1.0, murmure=0.0):
    """Rejoue la voix. {corps} < 1 : une gorge plus grande ; {murmure} : 1 = chuchoté."""
    n = timbre.shape[1]
    ou = np.arange(n) / corps
    timbre = np.array([np.exp(np.interp(ou, np.arange(n), np.log(ligne))) for ligne in timbre])
    souffle = np.array([np.interp(ou, np.arange(n), ligne) for ligne in souffle])
    souffle = np.clip(souffle + murmure, 0, 1)
    y = pyworld.synthesize(np.ascontiguousarray(f0, dtype=np.float64), np.ascontiguousarray(timbre), np.ascontiguousarray(souffle), FM, PAS * 1000)
    return resample_poly(y, 2, 1)


def transformer(x, hauteur, corps, murmure=0.0, relief=1.0, etirer=1.0):
    """{hauteur} : hauteur moyenne visée en Hz. {relief} > 1 accentue la mélodie naturelle de la phrase."""
    f0, timbre, souffle = analyser(x)
    parle = f0 > 0
    milieu = np.exp(np.log(f0[parle]).mean())
    f0 = np.where(parle, hauteur * (np.maximum(f0, 1) / milieu) ** relief, 0)
    if etirer != 1:
        i = np.minimum(np.arange(0, len(f0), 1 / etirer).astype(int), len(f0) - 1)
        f0, timbre, souffle = f0[i], timbre[i], souffle[i]
    y = refaire(f0, timbre, souffle, corps, murmure)
    return y / np.abs(y).max()


def tenir(phoneme, f0, corps, murmure=0.0):
    """Une voyelle tenue qui suit la hauteur {f0} (une valeur toutes les 5 ms) ; on parcourt le milieu de la voyelle en aller-retour."""
    h, timbre, souffle = analyser(dire(phoneme, 2.6, 0.5))
    bons = np.flatnonzero(h > 0)
    bons = bons[len(bons) // 4:3 * len(bons) // 4]
    tour = np.concatenate([bons, bons[::-1]])
    i = tour[(np.arange(len(f0)) * 0.6).astype(int) % len(tour)]
    y = refaire(f0, timbre[i], souffle[i], corps, murmure)
    return y / np.abs(y).max()


def poitrine(x, dose):
    """Renforce les graves de la cage thoracique et arrondit les aigus."""
    y = x + dose * filtre(x, 50, 230)
    return np.tanh(1.4 * y / np.abs(y).max())


def piece(x, duree, dose, fin=0.9, haut=3200):
    y = np.zeros(len(x) + int(fin * F))
    y[int(0.03 * F):int(0.03 * F) + len(x)] = x[:len(y) - int(0.03 * F)]
    return reverberer(y, duree, dose, haut)


def tremblant(points, duree, tremble=0.02):
    """Courbe de hauteur passant par {points} [(instant 0-1, Hz)], avec l'instabilité d'une vraie gorge."""
    n = int(duree / PAS)
    a = np.linspace(0, 1, n)
    f = np.exp(np.interp(a, [p[0] for p in points], np.log([p[1] for p in points])))
    lent = np.interp(np.arange(n), np.arange(0, n + 8, 8), rng.normal(0, tremble, len(np.arange(0, n + 8, 8))))
    return f * (1 + lent + rng.normal(0, tremble * 0.4, n))


def cri(points, duree, corps, voyelle="ˈæː", rauque=2.5, tremble=0.05, double=0.5):
    """Cri : une voyelle poussée, déchirée, et la même gorge plus bas en dessous."""
    a = tenir(voyelle, tremblant(points, duree, tremble), corps, 0.12)
    b = tenir(voyelle, tremblant([(i, f * 0.53) for i, f in points], duree, tremble), corps * 0.85, 0.2)
    n = min(len(a), len(b))
    x = a[:n] + double * b[:n]
    t = np.arange(n) / F
    x = np.tanh(rauque * x) * np.minimum(1, t / 0.04) * np.clip((t[-1] - t) / (0.35 * duree), 0, 1) ** 0.8
    return filtre(x, 60, 7000)


def pousser(phonemes, duree, points, corps=0.88, rape=0.45, lenteur=1.8):
    """Dit {phonemes} en {duree} secondes, à la hauteur {points}, d'une gorge enrouée : une vibration sur deux est plus faible."""
    f0, timbre, souffle = analyser(dire(phonemes, lenteur, 0.6))
    n = int(duree / PAS)
    i = np.linspace(0, len(f0) - 1, n).astype(int)
    f0, timbre, souffle = f0[i], timbre[i], souffle[i]
    parle = f0 > 0
    naturel = np.where(parle, (np.maximum(f0, 1) / np.exp(np.log(f0[parle]).mean())) ** 0.35, 1)
    voulu = tremblant(points, duree + PAS, 0.03)[:n] * naturel
    y = refaire(np.where(parle, voulu, 0), timbre, souffle, corps, 0.1)
    h = np.interp(np.arange(len(y)) / F, np.arange(n) * PAS, voulu)
    y *= 1 - rape * (0.5 + 0.5 * np.sin(np.pi * np.cumsum(h) / F))
    air = refaire(np.zeros(n), timbre, souffle, corps, 1)
    y = y / np.abs(y).max() + 0.16 * air / np.abs(air).max()
    t = np.arange(len(y)) / F
    return np.tanh(1.8 * y) * np.minimum(1, t / 0.05) * np.minimum(1, (t[-1] - t) / 0.09)


def noel():
    """« Ho... Hooo... » deux fois, le second qui traîne et s'enfonce ; un silence ; puis « Merry Christmas », lentement."""
    x = np.zeros(int(7 * F))
    g = rng.uniform(0.97, 1.03)
    poser(x, pousser("hˈoː.", 0.55, [(0, 60 * g), (0.3, 64 * g), (1, 55 * g)]), 0.05)
    poser(x, pousser("hˈoːoː.", 1.05, [(0, 58 * g), (0.2, 63 * g), (1, 46 * g)]), 1.15)
    voeux = pousser("mˈɛːɹi kɹˈɪsməs.", 1.5, [(0, 72 * g), (0.25, 78 * g), (0.6, 70 * g), (1, 56 * g)], 0.93, 0.32)
    poser(x, voeux + 1.6 * filtre(voeux, 1500, 9000), 3.1)
    return piece(poitrine(x[:int(4.65 * F)], 0.8), 2.4, 0.26, 1.0, 2600)


def noel_loin():
    """La même voix, très loin : le brouillard mange les aigus, les arbres renvoient l'écho."""
    x = np.concatenate([noel(), np.zeros(int(1.6 * F))])
    x = filtre(x, 90, 1300)
    for retard, force in ((0.31, 0.4), (0.67, 0.22), (1.1, 0.12)):
        poser(x, filtre(x, 120, 800)[:-int(retard * F)] * force, retard)
    return reverberer(x, 3.2, 0.6, 1500)


def rire_noel():
    x = np.zeros(int(6 * F))
    quand = 0.03
    for i, h in enumerate((66, 62, 58, 52)[:rng.integers(3, 5)]):
        duree = 0.42 + 0.13 * i
        poser(x, pousser("hˈoː.", duree, [(0, h), (0.25, h * 1.07), (1, h * 0.84)]) * (1 - 0.08 * i), quand)
        quand += duree + 0.12 + 0.05 * i
    return piece(poitrine(x[:int((quand + 0.1) * F)], 0.8), 2.2, 0.28)


def sursaut_noel():
    """Le jumpscare du géant : son « Ho » devient un hurlement, puis il ricane en s'éloignant."""
    hurle = cri([(0, 95), (0.12, 285), (0.55, 250), (1, 70)], 2.1, 0.86, "ˈɔː", 3.4, 0.07, 0.8)
    rit = np.zeros(int(3.4 * F))
    for quand, duree, h in ((0, 0.55, 64), (0.8, 0.65, 58), (1.75, 1.1, 52)):
        poser(rit, pousser("hˈoː.", duree, [(0, h), (0.25, h * 1.07), (1, h * 0.8)]), quand)
    return sursaut(1, hurle, 0.55 * poitrine(rit, 0.8))


def souffle_noel():
    """Il respire, la bouche ouverte."""
    x = np.zeros(int(3.4 * F))
    for quand, duree, corps, force in ((0.05, 1.1, 1.0, 0.45), (1.35, 1.8, 0.8, 1)):
        y = tenir("hˈɑː", tremblant([(0, 60), (1, 48)], duree), corps, 1)
        a = np.linspace(0, 1, len(y))
        poser(x, y * np.sin(np.pi * a ** 0.7) ** 1.3 * force, quand)
    rale = tenir("ˈʌː", tremblant([(0, 52), (1, 38)], 1.6, 0.07), 0.78, 0.35)
    poser(x, rale * np.sin(np.pi * np.linspace(0, 1, len(rale))) ** 1.5 * 0.5, 1.45)
    return piece(x, 1.0, 0.15, 0.4)


def murmure():
    phrase = ("aɪ sˈiː jˈuː.", "bɪhˈaɪnd jˈuː.", "dˈoʊnt tˈɜːn ɚɹˈaʊnd.")[murmure.tour % 3]
    murmure.tour += 1
    a = transformer(dire(phrase, 1.7, 0.6), 140, 1.02, 1)
    b = transformer(dire(phrase, 1.75, 0.6), 140, 1.12, 1)
    x = np.zeros(max(len(a), len(b)) + 4000)
    poser(x, a, 0)
    poser(x, b * 0.5, 0.06)
    return piece(x, 1.8, 0.3)


murmure.tour = 0


def grogne():
    """Krampus : une gorge de bête, qui roule."""
    duree = rng.uniform(1.3, 1.9)
    f0 = tremblant([(0, 88), (0.35, 118), (1, 76)], duree, 0.07)
    x = tenir("ˈʌː", f0, 0.88, 0.25) + 0.4 * tenir("ˈɔː", f0 * 1.51, 0.84, 0.2)
    t = np.arange(len(x)) / F
    x *= (0.65 + 0.35 * np.sin(2 * np.pi * np.cumsum(25 + 5 * np.sin(5 * t)) / F)) * np.sin(np.pi * (t / t[-1]) ** 0.6) ** 0.8
    return piece(np.tanh(2.2 * filtre(x, 70, 5000)), 1.4, 0.2)


def rire_lutin():
    """Petit rire pointu et rapide."""
    x = np.zeros(int(3 * F))
    quand = 0.02
    combien = rng.integers(5, 8)
    for i in range(combien):
        hi = transformer(dire("hˈiː.", 0.62, 0.9), (330 - 14 * i) * rng.uniform(0.94, 1.08), 1.27, 0.12, 1.3)[:int(0.24 * F)]
        poser(x, hi * np.minimum(1, np.arange(len(hi))[::-1] / 1500) * (1 - 0.07 * i), quand)
        quand += rng.uniform(0.15, 0.2)
    return piece(x[:int((quand + 0.2) * F)], 1.2, 0.18, haut=5000)


def rire_mere():
    """Vieille dame qui rit doucement, puis trop longtemps."""
    x = np.zeros(int(5 * F))
    quand = 0.02
    for i in range(5):
        ha = transformer(dire("hˈɑː.", 0.8 + 0.1 * i, 0.9), (225 - 15 * i) * rng.uniform(0.95, 1.05), 1.13, 0.2, 1.4)
        poser(x, ha * (0.7 + 0.08 * i), quand)
        quand += len(ha) / F * 0.62 + 0.03 * i
    return piece(x[:int((quand + 0.4) * F)], 1.8, 0.25, haut=4500)


def fredonne():
    """« Douce nuit » (1818) bouche fermée, un peu trop lente."""
    notes = ((392, 1.5), (440, 0.5), (392, 1), (329.6, 2.6), (392, 1.5), (440, 0.5), (392, 1), (329.6, 2.6))
    f0 = np.concatenate([np.full(int(d * 0.62 / PAS), f * 0.62) for f, d in notes])
    glisse = np.ones(14) / 14
    f0 = np.convolve(np.pad(f0, 14, "edge"), glisse, "same")[14:-14]
    t = np.arange(len(f0)) * PAS
    f0 = f0 * (1 + 0.013 * np.sin(2 * np.pi * 5.1 * t) + 0.012 * np.sin(2 * np.pi * 0.31 * t))
    x = tenir("mˈʌm", f0, 1.1, 0.15)
    a = np.ones(len(x))
    quand = 0
    for _, d in notes:
        u = np.arange(len(x)) / F - quand
        a *= 1 - 0.55 * np.exp(-(u / 0.05) ** 2)
        quand += d * 0.62
    t = np.arange(len(x)) / F
    return piece(filtre(x * a, 120, 2600) * np.clip((t[-1] - t) / 0.5, 0, 1), 2.2, 0.35, 1.2)


def sanglot():
    """La Noyée : des sanglots hachés, la gorge pleine d'eau."""
    x = np.zeros(int(4.4 * F))
    quand = 0.1
    for i in range(rng.integers(3, 5)):
        ha = transformer(dire("hˈʌ.", 0.7, 0.9), rng.uniform(250, 285) - 12 * i, 1.14, 0.4, 1.5)
        poser(x, ha * 0.8, quand)
        quand += rng.uniform(0.26, 0.36)
    plainte = tenir("ˈuː", tremblant([(0, 290), (0.25, 330), (1, 190)], 1.7, 0.03), 1.12, 0.35)
    a = np.linspace(0, 1, len(plainte))
    poser(x, plainte * np.sin(np.pi * a ** 0.6) * 0.8, quand + 0.12)
    for _ in range(26):
        u = temps(0.06)
        f = rng.uniform(300, 900)
        poser(x, np.sin(2 * np.pi * (f * u + f * 4 * u ** 2)) * np.exp(-u * 75) * rng.uniform(0.03, 0.16), rng.uniform(0.2, 3.6))
    return piece(filtre(x, 140, 3800), 2.6, 0.5, 0.9)


SONS = (
    ("joyeux_noel", noel, 3, 0.95), ("joyeux_noel_loin", noel_loin, 2, 0.85), ("rire_noel", rire_noel, 3, 0.9), ("souffle_noel", souffle_noel, 3, 0.8),
    ("hurlement_noel", lambda: piece(cri([(0, 110), (0.25, 235), (0.6, 205), (1, 85)], 2.0, 0.84), 1.8, 0.25), 2, 0.9),
    ("guetteur_murmure", murmure, 3, 0.85),
    ("guetteur_cri", lambda: piece(cri([(0, 210), (0.12, 450), (0.7, 410), (1, 190)], 1.6, 1.06, tremble=0.08, double=0.25), 2.2, 0.35), 2, 0.9),
    ("krampus_grogne", grogne, 3, 0.85),
    ("krampus_cri", lambda: piece(cri([(0, 120), (0.2, 270), (0.65, 235), (1, 95)], 1.9, 0.9, "ˈɑː", 3.0, 0.08, 0.4), 1.8, 0.25), 2, 0.9),
    ("lutin_rire", rire_lutin, 4, 0.8),
    ("lutin_cri", lambda: piece(cri([(0, 330), (0.15, 520), (0.7, 470), (1, 300)], 1.1, 1.28, "ˈiː", 2.2, 0.05, 0.35), 1.3, 0.2), 2, 0.85),
    ("mere_rire", rire_mere, 3, 0.8), ("mere_fredonne", fredonne, 1, 0.7),
    ("mere_cri", lambda: piece(cri([(0, 230), (0.15, 430), (0.7, 390), (1, 210)], 1.9, 1.12), 2.0, 0.3), 2, 0.9),
    ("noyee", sanglot, 3, 0.8),
    ("noyee_cri", lambda: piece(cri([(0, 260), (0.1, 480), (0.55, 440), (1, 190)], 1.8, 1.08, tremble=0.09), 2.4, 0.4), 1, 0.9),
)


if __name__ == "__main__":
    modele = onnxruntime.InferenceSession(sys.argv[1])
    choix = sys.argv[2:]
    if not choix or "sursaut1" in choix:
        ecrire("sursaut1", sursaut_noel(), 0.9)
    for nom, fabrique, nombre, niveau in SONS:
        if not choix or nom in choix:
            for i in range(nombre):
                ecrire(f"{nom}{i}", fabrique(), niveau)
