"""Fabrique les sons du mod, sans aucun enregistrement. Usage : python3 outils/sons.py (nécessite numpy et ffmpeg)."""
import json
import subprocess
from pathlib import Path

import numpy as np

SORTIE = Path(__file__).resolve().parent.parent / "src/main/resources/assets/guetteur"
F = 44100
rng = np.random.default_rng(24)


def temps(duree):
    return np.arange(int(duree * F)) / F


def poser(piste, son, quand):
    i = int(quand * F)
    n = min(len(son), len(piste) - i)
    if n > 0:
        piste[i:i + n] += son[:n]


def filtre(x, bas, haut):
    s = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / F)
    s *= 1 / (1 + (bas / np.maximum(f, 1)) ** 4) / (1 + (f / haut) ** 4)
    return np.fft.irfft(s, len(x))


def reverberer(x, duree, dose, haut=3500):
    """Grande pièce vide : convolution avec un bruit qui s'éteint."""
    t = temps(duree)
    ri = filtre(rng.normal(size=len(t)), 150, haut) * np.exp(-t * 6 / duree)
    ri /= np.sqrt((ri ** 2).sum())
    n = len(x) + len(ri)
    echo = np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(ri, n), n)[:len(x)]
    return x + echo * dose


def ecrire(nom, x, niveau=0.85):
    x = x / np.abs(x).max() * niveau
    fondu = np.minimum(1, np.minimum(np.arange(len(x)), np.arange(len(x))[::-1]) / (0.005 * F))
    (SORTIE / "sounds").mkdir(exist_ok=True)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(F), "-ac", "1", "-i", "-",
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "4",
                    str(SORTIE / f"sounds/{nom}.ogg")], input=(x * fondu * 32767).astype("<i2").tobytes(), check=True)


def lame(freq, force):
    """Une dent de boîte à musique, un peu fausse et rouillée."""
    t = temps(3.2)
    f = freq * 2 ** (rng.normal(0, 14) / 1200)
    son = sum(a * np.sin(2 * np.pi * f * r * t + rng.uniform(0, 6)) * np.exp(-t * d)
              for r, a, d in ((1, 1, 1.7), (1.004, 0.5, 1.5), (2.01, 0.28, 3.2), (3.02, 0.1, 5), (5.43, 0.13, 11)))
    clic = rng.normal(size=len(t)) * np.exp(-t * 900) * 0.25
    return (son * np.minimum(1, t / 0.002) + clic) * force


def boite_a_musique():
    """« Douce nuit » (1818), passée en mineur, qui ralentit et se dérègle jusqu'à s'arrêter."""
    demi = dict(C=0, D=2, Eb=3, F=5, G=7, Ab=8, B=11, c=12, d=14, eb=15, f=17)
    phrase = "G1.5 Ab.5 G1 Eb3 G1.5 Ab.5 G1 Eb3 d2 d1 B3 c2 c1 G3 Ab2 Ab1 c1.5 B.5 Ab1 G1.5 Ab.5 G1 Eb3 " \
             "Ab2 Ab1 c1.5 B.5 Ab1 G1.5 Ab.5 G1 Eb3 d2 d1 f1.5 d.5 B1 c3 eb3 c1.5 G.5 Eb1 G1.5 F.5 D1 C3"
    notes = []
    for mot in phrase.split():
        nom = mot.rstrip("0123456789.")
        notes.append((demi[nom], float(mot[len(nom):])))
    total = sum(d for _, d in notes)
    x = np.zeros(int(52 * F))
    quand, joue = 0.8, 0.0
    for i, (n, d) in enumerate(notes):
        avance = joue / total
        noire = 0.62 * (1 + 0.15 * avance + 1.1 * max(0, avance - 0.72) ** 1.5 * 6)
        force = rng.uniform(0.7, 1)
        fausse = -1 if i in (19, 33) else 0  # deux dents tordues
        poser(x, lame(523.25 * 2 ** ((n + fausse) / 12), force), quand + rng.normal(0, 0.012))
        if joue % 3 == 0:
            poser(x, lame(261.63 * 2 ** (rng.choice([0, 3, 7]) / 12), 0.4), quand)
        pas = d * noire
        for k in range(int(pas / 0.155)):  # cliquetis du mécanisme
            t = temps(0.03)
            poser(x, rng.normal(size=len(t)) * np.exp(-t * 260) * 0.035, quand + k * 0.155)
        quand += pas
        joue += d
    x = x[:int((quand + 2.5) * F)]
    # Ressort fatigué : la hauteur flotte, puis s'affaisse.
    t = np.arange(len(x)) / F
    fin = np.clip((t - quand * 0.72) / (quand * 0.28), 0, 1)
    vitesse = 1 + 0.006 * np.sin(2 * np.pi * 0.37 * t) + 0.004 * np.sin(2 * np.pi * 1.9 * t) - 0.12 * fin ** 2
    x = np.interp(np.cumsum(vitesse) / F, t, x)
    x = reverberer(x, 2.6, 0.55)
    grave = sum(np.sin(2 * np.pi * f * t) for f in (65.4, 65.9, 98.3)) * (0.5 + 0.5 * np.sin(2 * np.pi * t / 9))
    return x + grave * 0.07 * np.minimum(1, t / 4)


def chaine():
    """Des maillons qui s'entrechoquent et raclent le sol."""
    x = np.zeros(int(1.1 * F))
    quand = 0.0
    while quand < 0.75:
        t = temps(0.3)
        base = rng.uniform(900, 1900)
        maillon = sum(rng.uniform(0.3, 1) * np.sin(2 * np.pi * base * r * t + rng.uniform(0, 6)) * np.exp(-t * rng.uniform(16, 45))
                      for r in (1, 1.51, 2.27, 3.41, 4.63, 6.2))
        maillon += rng.normal(size=len(t)) * np.exp(-t * 160) * 1.3
        poser(x, maillon * rng.uniform(0.25, 1) * (1 - quand * 0.6), quand)
        quand += rng.exponential(0.045) + 0.012
    racle = filtre(rng.normal(size=len(x)), 700, 3200) * np.sin(np.pi * np.arange(len(x)) / len(x)) ** 2
    return reverberer(x + racle * 1.6, 0.8, 0.25, 5000)


def grelots():
    """Une secousse de grelots fêlés."""
    x = np.zeros(int(0.9 * F))
    for coup in (0.0, 0.17):
        for _ in range(9):
            t = temps(0.5)
            f = rng.uniform(2100, 3900)
            g = sum(a * np.sin(2 * np.pi * f * r * t) * np.exp(-t * d) for r, a, d in ((1, 1, 12), (1.017, 0.7, 13), (1.63, 0.4, 20), (2.4, 0.25, 30)))
            poser(x, g * rng.uniform(0.4, 1), coup + abs(rng.normal(0, 0.022)))
    return reverberer(x, 0.9, 0.3, 7000)


def rituel():
    """Nappe de la dernière nuit : bourdon grave, souffle et cloche lointaine."""
    t = temps(36)
    x = sum(a * np.sin(2 * np.pi * f * t + 2 * np.sin(2 * np.pi * v * t)) for f, a, v in
            ((49, 1, 0.05), (49.6, 0.9, 0.07), (73.4, 0.6, 0.04), (77.8, 0.45, 0.06), (103.8, 0.22, 0.09), (155.6, 0.12, 0.11)))
    vent = filtre(rng.normal(size=len(t)), 250, 900)
    x += vent / vent.std() * (0.25 + 0.2 * np.sin(2 * np.pi * t / 11))
    for quand in np.arange(2, 33, 6.0):
        u = temps(6)
        cloche = sum(a * np.sin(2 * np.pi * 146.8 * r * u) * np.exp(-u * d) for r, a, d in ((0.5, 0.7, 0.5), (1, 1, 0.7), (1.19, 0.7, 0.9), (2, 0.5, 1.4), (2.74, 0.3, 2.2)))
        poser(x, cloche * 1.1, quand)
    return reverberer(x, 3, 0.4) * np.minimum(1, np.minimum(t / 3, (36 - t) / 3))


# Chants traditionnels, tous dans le domaine public : note, durée en noires.
CHANTS = {
    "douce_nuit": (3, "G1.5 A.5 G1 E3 G1.5 A.5 G1 E3 d2 d1 B3 c2 c1 G3 A2 A1 c1.5 B.5 A1 G1.5 A.5 G1 E3 "
                      "A2 A1 c1.5 B.5 A1 G1.5 A.5 G1 E3 d2 d1 f1.5 d.5 B1 c3 e3 c1.5 G.5 E1 G1.5 F.5 D1 C3"),
    "mon_beau_sapin": (3, "r2.5 G.5 c.75 c.25 c1.5 d.5 e.75 e.25 e1.5 e.5 d.5 e.5 f1 B1 d1 c1 r.5 G.5 c.75 c.25 c1.5 d.5 e.75 e.25 e1.5 e.5 "
                          "d.5 e.5 f1 B1 d1 c1 r.5 g.5 g.5 e.5 a1.5 g.5 g.5 f.5 f1.5 f.5 f.5 d.5 g1.5 f.5 f.5 e.5 e1.5 "
                          "G.5 c.75 c.25 c1.5 d.5 e.75 e.25 e1.5 e.5 d.5 e.5 f1 B1 d1 c2"),
    "vive_le_vent": (4, "E1 E1 E2 E1 E1 E2 E1 G1 C1.5 D.5 E4 F1 F1 F1.5 F.5 F1 E1 E1 E.5 E.5 E1 D1 D1 E1 D2 G2 "
                        "E1 E1 E2 E1 E1 E2 E1 G1 C1.5 D.5 E4 F1 F1 F1.5 F.5 F1 E1 E1 E.5 E.5 G1 G1 F1 D1 C4"),
}


def ambiance(nuit):
    """Fond musical : boîte à musique feutrée sur nappe. De nuit, en mineur, plus grave et plus lent."""
    gamme = dict(C=0, D=2, E=4, F=5, G=7, A=9, B=11, c=12, d=14, e=16, f=17, g=19, a=21)
    if nuit:
        gamme.update(E=3, A=8, e=15, a=20)
    tierce = 3 if nuit else 4
    accords = ((0, tierce, 7), (5, 5 + tierce, 12), (7, 11, 14))
    base = 523.25 * 2 ** ((-5 if nuit else 0) / 12)
    noire = 0.98 if nuit else 0.72
    ordre = ("douce_nuit", "vive_le_vent", "mon_beau_sapin") if nuit else ("mon_beau_sapin", "douce_nuit", "vive_le_vent")
    x = np.zeros(int(400 * F))
    quand = 1.5
    for nom in ordre:
        mesure, chant = CHANTS[nom]
        joue = 0.0
        mesures = {}
        for mot in chant.split():
            note, duree = mot[0], float(mot[1:])
            if note != "r":
                n = gamme[note]
                poser(x, lame(base * 2 ** (n / 12), rng.uniform(0.55, 0.8)), quand + joue * noire + rng.normal(0, 0.008))
                poids = mesures.setdefault(int(joue // mesure), np.zeros(12))
                poids[n % 12] += min(duree, mesure - joue % mesure) * (1.5 if joue % mesure == 0 else 1)
            joue += duree
        for m, poids in mesures.items():
            accord = max(accords, key=lambda a: sum(poids[n % 12] for n in a) + 0.1 * (a[0] == 0))
            t = temps(mesure * noire + 1.6)
            enveloppe = np.minimum(1, t / 0.9) * np.minimum(1, (t[-1] - t) / 1.5)
            nappe = sum(np.sin(2 * np.pi * base / 4 * 2 ** (n / 12) * f * t) for n in accord for f in (1, 1.003, 0.997))
            poser(x, nappe * enveloppe * (0.075 if nuit else 0.05), quand + m * mesure * noire)
            for k in range(0 if nuit else mesure):  # arpège discret
                poser(x, lame(base / 2 * 2 ** (accord[k % 3] / 12), 0.16), quand + (m * mesure + k) * noire)
        quand += joue * noire + (7 if nuit else 4)
    x = reverberer(x[:int(quand * F)], 3.2 if nuit else 2.2, 0.7 if nuit else 0.4)
    if nuit:
        t = np.arange(len(x)) / F
        vent = filtre(rng.normal(size=len(x)), 200, 700)
        x += vent / vent.std() * 0.05 * (1 + 0.7 * np.sin(2 * np.pi * t / 13))
    return x


# ---------------------------------------------------------------- Le père Noël monstrueux

def voix(hauteur, voyelle, souffle, rauque=0.5):
    """Voix de gorge : bourdon grave et irrégulier passé dans les résonances d'une bouche. {hauteur} et {souffle} varient dans le temps."""
    n = len(hauteur)
    reperes = np.arange(0, n + 900, 900)
    tremble = np.interp(np.arange(n), reperes, rng.normal(0, 0.035, len(reperes)))
    phase = np.cumsum(hauteur * (1 + tremble)) / F
    dent = 1 - 2 * (phase % 1)
    # Une impulsion sur deux plus faible, et une seconde gorge une octave plus bas : rien d'humain.
    source = dent * (1 - rauque * (np.floor(phase) % 2)) + 0.8 * (1 - 2 * (phase * 0.5 % 1)) + 0.35 * (1 - 2 * (phase * 1.06 % 1))
    air = rng.normal(size=n)
    source = source + air * (0.25 + souffle)
    spectre = np.fft.rfft(source)
    f = np.fft.rfftfreq(n, 1 / F)
    bouche = sum(a / (1 + ((f - c) / l) ** 2) for c, l, a in voyelle)
    x = np.fft.irfft(spectre * (bouche + 0.015), n)
    return x / np.abs(x).max()


GORGE_O = ((330, 60, 1), (640, 80, 0.75), (2100, 160, 0.16), (2900, 220, 0.08))
GORGE_A = ((560, 90, 1), (980, 130, 0.8), (2300, 220, 0.4), (3300, 300, 0.25))


def rire():
    """« Ho... ho... ho... », de plus en plus lent, le dernier s'éteint dans un râle."""
    x = np.zeros(int(4.6 * F))
    quand = 0.05
    base = rng.uniform(74, 84)
    for i, duree in enumerate((0.5, 0.58, 1.7)):
        t = temps(duree)
        a = t / duree
        hauteur = base * (1 - 0.09 * i) * (1.16 - (0.34 if i < 2 else 0.62) * a)
        attaque = np.minimum(1, t / 0.07) ** 1.5
        h = np.exp(-t * 16) * 2.2 + (0.9 * a if i == 2 else 0)
        enveloppe = attaque * (1 - a) ** (0.8 if i < 2 else 0.55)
        ho = voix(hauteur, GORGE_O, h, 0.5 + 0.2 * i) * enveloppe
        poser(x, np.tanh(ho * 3.2) * (1 + 0.12 * i), quand)
        quand += duree + rng.uniform(0.1, 0.16) + 0.08 * i
    return reverberer(np.tanh(filtre(x, 45, 5200) * 1.5), 2.4, 0.28, 2600)


def souffle():
    """Respiration encombrée : il aspire en sifflant, puis relâche un grognement mouillé."""
    x = np.zeros(int(3.2 * F))
    t = temps(1.05)
    a = t / t[-1]
    inspire = filtre(rng.normal(size=len(t)), 500, 2300)
    siffle = np.sin(2 * np.pi * np.cumsum(430 + 260 * a + 30 * np.sin(2 * np.pi * 23 * t)) / F) * 0.25
    poser(x, (inspire / inspire.std() * 0.3 + siffle) * np.sin(np.pi * a) ** 1.4 * 0.7, 0.05)
    t = temps(1.6)
    a = t / t[-1]
    rale = voix(58 - 20 * a, GORGE_A, 1.1 + a, 0.8) * np.sin(np.pi * a ** 0.6) ** 1.1
    bulles = np.zeros(len(t))
    for _ in range(38):
        u = temps(0.05)
        f = rng.uniform(260, 900)
        poser(bulles, np.sin(2 * np.pi * (f * u + f * 5 * u ** 2)) * np.exp(-u * 85) * rng.uniform(0.2, 1), rng.uniform(0.1, 1.45))
    poser(x, np.tanh(rale * 2.4) + bulles * 0.3, 1.2)
    return reverberer(x, 1.2, 0.3, 3000)


def hurlement():
    """Le rire se déchire en cri quand il se jette sur sa proie."""
    t = temps(2.6)
    a = t / t[-1]
    couches = np.zeros(len(t))
    for ecart, force in ((1, 1), (1.06, 0.8), (1.41, 0.7), (0.5, 0.9), (2.12, 0.4)):
        hauteur = ecart * (95 + 330 * np.sin(np.pi * np.minimum(1, a * 1.15) ** 0.55) + 22 * np.sin(2 * np.pi * 31 * t))
        couches += voix(hauteur, GORGE_A, 0.5, 0.35) * force
    cri = np.tanh(couches * 2.6) * np.minimum(1, t / 0.05) * (1 - a) ** 0.6
    choc = np.sin(2 * np.pi * np.cumsum(34 + 60 * np.exp(-t * 9)) / F) * np.exp(-t * 2.4)
    x = np.zeros(int(4.2 * F))
    poser(x, filtre(cri, 70, 6500) + choc * 0.9, 0.02)
    return reverberer(x, 2.4, 0.45, 3800)


def theme_pere_noel():
    """« Vive le vent » (1857) agonisant : cloches fausses en mineur, cœur qui bat, cordes qui grincent et rires lointains."""
    longueur = 54
    t = temps(longueur)
    x = np.zeros(len(t))
    gamme = dict(C=0, D=1, E=3, F=5, G=6)  # deux notes abaissées : l'air reste reconnaissable, mais malade
    quand, noire = 4.0, 0.62
    for mot in CHANTS["vive_le_vent"][1].split():
        duree = float(mot[1:])
        if quand > longueur - 7:
            break
        u = temps(4)
        f = 293.7 * 2 ** (gamme[mot[0]] / 12) * 2 ** (rng.normal(0, 22) / 1200)
        cloche = sum(k * np.sin(2 * np.pi * f * r * u * (1 - 0.004 * u)) * np.exp(-u * d)
                     for r, k, d in ((0.5, 0.5, 0.8), (1, 1, 1.1), (1.19, 0.6, 1.4), (2.03, 0.35, 2.4), (2.76, 0.3, 3.5)))
        poser(x, cloche * rng.uniform(0.32, 0.5), quand + rng.normal(0, 0.03))
        quand += duree * noire
        noire *= 1.006
    for f, k, v in ((36.7, 1, 0.05), (38.9, 0.9, 0.07), (55, 0.6, 0.04), (77.8, 0.4, 0.09)):
        x += k * 0.42 * np.sin(2 * np.pi * f * t + 3 * np.sin(2 * np.pi * v * t))
    for debut in np.arange(1, longueur - 1.5, 1.12):
        u = temps(0.35)
        for retard, force in ((0, 1), (0.27, 0.65)):
            poser(x, np.sin(2 * np.pi * np.cumsum(44 + 50 * np.exp(-u * 45)) / F) * np.exp(-u * 14) * force * 1.5, debut + retard)
    for debut in (9, 23, 37, 46):
        u = temps(6)
        a = u / 6
        cordes = sum(1 - 2 * ((np.cumsum(f * (1 + 0.05 * a + 0.006 * np.sin(2 * np.pi * v * u))) / F) % 1)
                     for f, v in ((622, 5.1), (659, 6.3), (698, 4.7), (932, 5.8)))
        poser(x, filtre(cordes, 400, 3600) * a ** 2 * np.minimum(1, (1 - a) * 9) * 0.12, debut)
    for debut in (15, 41):
        poser(x, filtre(rire(), 90, 900) * 0.8, debut)
    x = reverberer(np.tanh(x * 0.55), 3.2, 0.5)
    return x * np.minimum(1, np.minimum(t / 2, (longueur - t) / 2.5))


def pere_noel(declares):
    global rng
    rng = np.random.default_rng(66)
    for nom, fabrique, nombre in (("rire_noel", rire, 3), ("souffle_noel", souffle, 3), ("hurlement_noel", hurlement, 2)):
        for i in range(nombre):
            ecrire(f"{nom}{i}", fabrique(), 0.9)
        declares[nom] = {"sounds": [f"guetteur:{nom}{i}" for i in range(nombre)]}
    ecrire("theme_pere_noel", theme_pere_noel())
    declares["theme_pere_noel"] = {"sounds": [{"name": "guetteur:theme_pere_noel", "stream": True, "volume": 0.6, "attenuation_distance": 48}]}


# ---------------------------------------------------------------- La montagne, la nuit

def glisser(hauteur):
    """Sinus dont la hauteur (en Hz) varie dans le temps."""
    return np.sin(2 * np.pi * np.cumsum(hauteur) / F)


def bosse(t, debut, fin, montee=0.3):
    """Enveloppe douce entre deux instants."""
    a = np.clip((t - debut) / (fin - debut), 0, 1)
    return np.minimum(1, a / montee) ** 1.5 * np.minimum(1, (1 - a) / (1 - montee)) ** 1.5


def vent_hurlant():
    """Une rafale siffle dans les rochers ; on croirait qu'elle murmure."""
    t = temps(9)
    x = np.zeros(len(t))
    souffle_ = rng.normal(size=len(t))
    for f, v in ((420, 0.21), (640, 0.33), (980, 0.27)):
        bande = filtre(souffle_, f * 0.93, f * 1.07)
        x += bande / bande.std() * (0.5 + 0.5 * np.sin(2 * np.pi * v * t + f)) ** 2
    x += 0.35 * glisser(520 + 180 * np.sin(2 * np.pi * 0.13 * t) + 9 * np.sin(2 * np.pi * 5 * t)) * bosse(t, 1.5, 8)
    grondement = filtre(souffle_, 60, 260)
    x += grondement / grondement.std() * 0.5
    for _ in range(9):  # syllabes chuchotées
        u = temps(rng.uniform(0.18, 0.4))
        c = rng.uniform(1300, 2800)
        syllabe = filtre(rng.normal(size=len(u)), c * 0.8, c * 1.25) * np.sin(np.pi * u / u[-1]) ** 2
        poser(x, syllabe / syllabe.std() * 0.45, rng.uniform(2.5, 6.5))
    return reverberer(x * bosse(t, 0, 9, 0.45), 2.5, 0.4)


def hurlement_lointain():
    """Un loup, d'abord. Puis la note monte trop haut et se dédouble : ce n'en est pas un."""
    t = temps(8)
    a = np.clip(t / 5, 0, 1)
    base = 230 + 260 * rampe_douce(0, 0.22, a) + 60 * rampe_douce(0.55, 0.75, a) - 260 * rampe_douce(0.8, 1, a)
    vibre = 1 + 0.012 * np.sin(2 * np.pi * 5.3 * t) * a
    x = sum(k * glisser(base * vibre * r) for r, k in ((1, 1), (2, 0.5), (3, 0.22), (4, 0.08)))
    x += 0.7 * rampe_douce(0.45, 0.7, a) * sum(k * glisser(base * vibre * r) for r, k in ((1.07, 1), (0.53, 0.8), (2.14, 0.3)))
    x = (x + filtre(rng.normal(size=len(t)), 300, 1500) * 0.5) * bosse(t, 0.05, 5, 0.2)
    return reverberer(filtre(x, 150, 1500), 4, 1.3, 1600)


def avalanche():
    """Un craquement, puis toute une pente qui descend."""
    t = temps(9)
    b = rng.normal(size=len(t))
    x = filtre(b, 28, 130) * 5 * bosse(t, 0.6, 8.8, 0.35) + filtre(b, 200, 900) * 0.5 * bosse(t, 1.5, 7.5, 0.4)
    for _ in range(60):
        u = temps(0.5)
        f = rng.uniform(38, 110)
        poser(x, np.sin(2 * np.pi * np.cumsum(f * (1 + np.exp(-u * 30))) / F) * np.exp(-u * 11) * rng.uniform(0.3, 1.4), rng.triangular(0.8, 3.6, 7.5))
    u = temps(0.4)
    poser(x, filtre(rng.normal(size=len(u)), 300, 3000) * np.exp(-u * 25) * 4, 0.3)
    return reverberer(np.tanh(x * 0.6), 3, 0.5, 900)


def glace():
    """La glace d'un lac qui travaille : des coups de laser graves, dispersés par la surface gelée."""
    x = np.zeros(int(7 * F))
    for quand in np.sort(rng.uniform(0.1, 4, 5)):
        u = temps(1.6)
        haut, bas = rng.uniform(1500, 3600), rng.uniform(70, 130)
        coup = glisser(bas + (haut - bas) * np.exp(-u * rng.uniform(16, 30))) * np.exp(-u * 4.5)
        poser(x, coup * rng.uniform(0.4, 1), quand)
        craque = filtre(rng.normal(size=len(u)), 900, 5000) * np.exp(-u * 60)
        poser(x, craque * 1.2, quand)
    t = np.arange(len(x)) / F
    gemit = glisser(85 + 25 * np.sin(2 * np.pi * 0.4 * t) + 8 * np.sin(2 * np.pi * 3.1 * t)) + 0.5 * glisser(171 + 52 * np.sin(2 * np.pi * 0.4 * t))
    return reverberer(x + gemit * 0.35 * bosse(t, 2.5, 6.5), 3.2, 0.8, 3000)


def trompe():
    """Un son énorme et grave venu de derrière les sommets, sans origine."""
    t = temps(10)
    f = 41 * (1 + 0.03 * np.sin(2 * np.pi * 0.17 * t)) * (1 - 0.12 * rampe_douce(0.6, 1, t / 8))
    x = sum(np.sign(glisser(f * r)) * k for r, k in ((1, 1), (1.006, 0.8), (1.498, 0.5), (2.01, 0.4)))
    x = filtre(x, 30, 420) * bosse(t, 0.1, 4, 0.3) + filtre(x, 30, 300) * bosse(t, 4.4, 8, 0.3) * 0.8
    return reverberer(np.tanh(x * 1.2), 4.5, 0.9, 700)


def comptine():
    """Des enfants chantonnent quelque part dans la neige, tout près de l'accord juste."""
    x = np.zeros(int(9 * F))
    quand = 0.4
    for n, d in ((7, 0.75), (8, 0.3), (7, 0.55), (3, 1.5), (7, 0.75), (8, 0.3), (7, 0.55), (2, 2.1)):
        u = temps(d + 0.25)
        for _ in range(3):
            h = 440 * 2 ** (n / 12) * 2 ** (rng.normal(0, 28) / 1200) * (1 + 0.008 * np.sin(2 * np.pi * rng.uniform(4.5, 6) * u)) * (1 - 0.05 * rampe_douce(0.6, 1, u / u[-1]))
            note = glisser(h) + 0.35 * glisser(h * 2) + 0.1 * glisser(h * 3) + filtre(rng.normal(size=len(u)), 900, 2500) * 0.12
            poser(x, note * np.minimum(1, u / 0.09) * np.minimum(1, (u[-1] - u) / 0.2), quand + rng.uniform(0, 0.05))
        quand += d
    return reverberer(filtre(x, 250, 2200), 3, 0.55, 2200)


def rampe_douce(a, b, x):
    k = np.clip((x - a) / (b - a), 0, 1)
    return k * k * (3 - 2 * k)


MONTAGNE = {"montagne_vent": (vent_hurlant, 2), "montagne_hurlement": (hurlement_lointain, 2), "montagne_avalanche": (avalanche, 1),
            "montagne_glace": (glace, 2), "montagne_trompe": (trompe, 1), "montagne_comptine": (comptine, 1)}


def montagne(declares):
    global rng
    rng = np.random.default_rng(77)
    for nom, (fabrique, nombre) in MONTAGNE.items():
        for i in range(nombre):
            ecrire(f"{nom}{i}", fabrique(), 0.85)
        declares[nom] = {"sounds": [f"guetteur:{nom}{i}" for i in range(nombre)]}


# ---------------------------------------------------------------- Sursauts : un son par créature, calé sur l'image
# 0 à 0,5 s : le souffle aspire tout. 0,5 s : le visage frappe. Ensuite : le cri, puis une musique qui se décompose.

IMPACT = 0.5


def cordes(notes, t, glisse, vibrato=6.0):
    """Section de violons frottés trop fort, chacun avec son propre tremblement."""
    x = np.zeros(len(t))
    for n in notes:
        f = 440 * 2 ** (n / 12) * (1 + glisse) * (1 + 0.012 * np.sin(2 * np.pi * rng.uniform(0.8, 1.2) * vibrato * t + rng.uniform(0, 6)))
        x += 1 - 2 * ((np.cumsum(f) / F + rng.uniform()) % 1)
    return x / len(notes)


def cri(visage, t):
    """La voix propre à chaque créature."""
    a = t / t[-1]
    arc = np.sin(np.pi * np.minimum(1, a * 1.1) ** 0.45)
    if visage == 0:    # Guetteur : un cri de gorge déchirée, sans âge
        h, bouche, r = 210 + 420 * arc + 40 * np.sin(2 * np.pi * 37 * t), GORGE_A, 0.5
    elif visage == 1:  # Père Noël : un rugissement énorme
        h, bouche, r = 80 + 230 * arc + 16 * np.sin(2 * np.pi * 24 * t), GORGE_A, 0.6
    elif visage == 2:  # Krampus : un bouc qu'on égorge
        h, bouche, r = (260 + 240 * arc) * (1 + 0.16 * np.sign(np.sin(2 * np.pi * 15 * t))), GORGE_A, 0.3
    elif visage == 3:  # Lutin : un gosse qui rit en hurlant
        h, bouche, r = (520 + 520 * arc) * (1 + 0.22 * np.sin(2 * np.pi * 8.5 * t)), ((800, 120, 1), (1500, 200, 0.9), (3100, 300, 0.5)), 0.2
    elif visage == 5:  # Noyée : un hurlement aspiré, étranglé d'eau
        h, bouche, r = (360 + 700 * rampe_douce(0, 0.3, a) - 420 * rampe_douce(0.55, 1, a)) * (1 + 0.1 * np.sin(2 * np.pi * (11 + 9 * a) * t)), ((620, 80, 1), (1700, 160, 0.8), (3300, 260, 0.55)), 0.35
    else:              # Mère Noël : une plainte de femme qui monte jusqu'à se briser
        h, bouche, r = (300 + 640 * rampe_douce(0, 0.45, a) - 300 * a ** 4) * (1 + 0.035 * np.sin(2 * np.pi * 7 * t)), ((700, 90, 1), (1250, 140, 0.8), (2900, 260, 0.5)), 0.15
    x = sum(voix(h * e, bouche, 0.45, r) * k for e, k in ((1, 1), (1.059, 0.7), (1.5, 0.35), (0.5, 0.7)))
    return np.tanh(x * 2.8) * np.minimum(1, t / 0.02) * (1 - a) ** 0.55


def sursaut(visage):
    x = np.zeros(int(7.2 * F))
    t = temps(IMPACT)
    a = t / IMPACT
    aspire = filtre(rng.normal(size=len(t)), 400, 6000)
    poser(x, (aspire / aspire.std() * 0.22 + 0.25 * cordes((14, 15, 20), t, 0.5 * a ** 2)) * a ** 3, 0)
    # Le choc : grave, métal et piano écrasé
    t = temps(2.2)
    poser(x, glisser(30 + 110 * np.exp(-t * 14)) * np.exp(-t * 2.2) * 1.5, IMPACT)
    fracas = filtre(rng.normal(size=len(t)), 500, 9000)
    poser(x, fracas / fracas.std() * np.exp(-t * 9) * 0.4, IMPACT)
    piano = sum(np.sin(2 * np.pi * 55 * 2 ** (n / 12) * r * t) * np.exp(-t * (1.2 + r)) / r for n in (0, 1, 6, 11, 13, 18) for r in (1, 2.01, 3.03, 4.08))
    poser(x, piano * 0.13, IMPACT)
    t = temps(2.0)
    poser(x, cri(visage, t) * 0.95, IMPACT + 0.01)
    # Coups d'archet stridents, de plus en plus serrés
    for i, quand in enumerate((0, 0.27, 0.52, 0.75, 0.96, 1.15)):
        t = temps(0.24)
        poser(x, np.tanh(cordes((24, 25, 30, 31, 37), t, 0.05 * t) * 3) * np.exp(-t * 7) * np.minimum(1, t / 0.004) * (0.42 - 0.03 * i), IMPACT + quand)
    # Puis la grappe de cordes s'effondre, sur un bourdon et une boîte à musique qui meurt
    t = temps(5.4)
    a = t / t[-1]
    grappe = filtre(cordes((0, 1, 2, 5, 6, 7, 11, 12), t, -0.55 * a ** 1.6, 4), 120, 2600)
    poser(x, grappe * bosse(t, 0, 5.4, 0.22) * 0.8, IMPACT + 1.1)
    bourdon = glisser(36.7 + 0 * t) + glisser(38.9 + 0 * t) + 0.6 * glisser(55 - 6 * a)
    poser(x, bourdon * bosse(t, 0, 5.4, 0.15) * 0.22, IMPACT + 1.1)
    for i, n in enumerate((7, 8, 7, 3)):
        poser(x, lame(1046.5 * 2 ** ((n - i * 0.35) / 12), 0.3), IMPACT + 2.5 + i * 0.62 + i * i * 0.05)
    fin = np.arange(len(x)) / F
    x = reverberer(np.tanh(x * 1.25), 2.4, 0.22, 4000)
    return x * np.minimum(1, (fin[-1] - fin) / 1.2)


def sursaut_bref():
    """Quand un monstre arrive : un coup d'archet, un battement, et c'est fini."""
    x = np.zeros(int(1.9 * F))
    for quand, force in ((0.05, 0.75), (0.3, 1)):
        t = temps(0.5)
        poser(x, np.tanh(cordes((18, 19, 24, 25, 30), t, 0.08 * t) * 3) * np.exp(-t * 6) * np.minimum(1, t / 0.004) * 0.5 * force, quand)
        poser(x, glisser(38 + 80 * np.exp(-t * 18)) * np.exp(-t * 5) * force, quand)
    t = temps(0.8)
    a = t / t[-1]
    poser(x, np.tanh(voix(170 + 240 * np.sin(np.pi * a), GORGE_A, 1.6, 0.6) * 2) * np.sin(np.pi * a ** 0.6) * 0.45, 0.3)
    return reverberer(np.tanh(x * 1.2), 1.3, 0.25, 4000)


def joyeux_noel():
    """« Ho, ho, ho... Merry Christmas » : voix de synthèse (espeak-ng) ralentie et doublée d'une gorge plus grave."""
    dit = np.zeros(int(7 * F))
    quand = 0.05
    for texte, debit, hauteur, pause in (("Hoh!", 120, 22, 0.12), ("Hoh!", 120, 18, 0.12), ("Hoh!", 105, 12, 0.45), ("Merry", 118, 24, 0.0), ("Christmas!", 100, 16, 0)):
        brut = subprocess.run(["espeak-ng", "-v", "en-us+m3", "-s", str(debit), "-p", str(hauteur), "-a", "170", "--stdout", texte], capture_output=True, check=True).stdout
        son = np.frombuffer(subprocess.run(["ffmpeg", "-loglevel", "error", "-i", "-", "-f", "f32le", "-ac", "1", "-ar", str(F), "-"], input=brut, capture_output=True, check=True).stdout, "<f4")
        actif = np.flatnonzero(np.abs(son) > 0.02)
        son = son[actif[0]:actif[-1]]
        # Bouche plus grande : tout descend d'un cran, un peu plus lentement.
        n = int(len(son) / 0.8)
        son = np.interp(np.arange(n) * 0.8, np.arange(len(son)), son)
        poser(dit, son / np.abs(son).max(), quand)
        quand += n / F + pause
    dit = dit[:int((quand + 1.6) * F)]
    n = len(dit)
    t = np.arange(n) / F
    grave = dit * np.sin(2 * np.pi * 41 * t)  # râle qui double chaque syllabe
    air = filtre(rng.normal(size=n), 700, 4200)
    force = np.sqrt(np.maximum(0, filtre(dit ** 2, 1, 14)))
    x = np.tanh(dit * 1.6) + 0.55 * filtre(grave, 40, 1800) + air / air.std() * force * 0.12
    return reverberer(x, 2.2, 0.22, 2600)


def sursauts(declares):
    global rng
    rng = np.random.default_rng(88)
    for i in range(6):
        ecrire(f"sursaut{i}", sursaut(i), 0.97)
        declares[f"sursaut{i}"] = {"sounds": [{"name": f"guetteur:sursaut{i}", "preload": True}]}
    ecrire("sursaut_bref", sursaut_bref(), 0.9)
    declares["sursaut_bref"] = {"sounds": [{"name": "guetteur:sursaut_bref", "preload": True}]}
    ecrire("joyeux_noel", joyeux_noel(), 0.95)
    declares["joyeux_noel"] = {"sounds": ["guetteur:joyeux_noel"]}


def sanglot():
    """Une femme qui pleure la bouche pleine d'eau, dans une grotte."""
    x = np.zeros(int(4.2 * F))
    quand = 0.1
    base = rng.uniform(270, 330)
    for i in range(rng.integers(3, 6)):
        t = temps(rng.uniform(0.35, 0.75))
        a = t / t[-1]
        h = base * (1.12 - 0.3 * a) * (1 + 0.03 * np.sin(2 * np.pi * 6.5 * t))
        eau = 0.6 + 0.4 * np.sin(2 * np.pi * (17 + 5 * np.sin(9 * t)) * t)
        poser(x, voix(h, ((480, 70, 1), (1050, 130, 0.5), (2700, 240, 0.25)), 0.9, 0.3) * np.sin(np.pi * a ** 0.6) * eau * 0.6, quand)
        quand += t[-1] + rng.uniform(0.02, 0.3)
    for _ in range(9):  # gouttes
        t = temps(0.12)
        f0 = rng.uniform(700, 1700)
        poser(x, np.sin(2 * np.pi * (f0 * t + f0 * 2.2 * t ** 2)) * np.exp(-t * 38) * rng.uniform(0.08, 0.25), rng.uniform(0, 3.9))
    return reverberer(x, 2.8, 0.45, 3200)


def noyee(declares):
    global rng
    rng = np.random.default_rng(131)
    for i in range(3):
        ecrire(f"noyee{i}", sanglot(), 0.8)
    declares["noyee"] = {"sounds": [f"guetteur:noyee{i}" for i in range(3)]}
    t = temps(1.7)
    x = np.zeros(int(2.6 * F))
    poser(x, cri(5, t), 0.02)
    ecrire("noyee_cri", reverberer(x, 2.2, 0.3, 4500), 0.9)
    declares["noyee_cri"] = {"sounds": ["guetteur:noyee_cri"]}


if __name__ == "__main__":
    ecrire("musique_noel", boite_a_musique())
    ecrire("rituel", rituel())
    declares = {"musique_noel": {"sounds": [{"name": "guetteur:musique_noel", "stream": True, "volume": 0.35, "attenuation_distance": 48}]},
                "rituel": {"sounds": [{"name": "guetteur:rituel", "stream": True}]}}
    for nom, fabrique in (("chaines", chaine), ("grelots", grelots)):
        for i in range(4):
            ecrire(f"{nom}{i}", fabrique(), 0.7)
        declares[nom] = {"sounds": [f"guetteur:{nom}{i}" for i in range(4)]}
    for nom, nuit in (("ambiance_jour", False), ("ambiance_nuit", True)):
        ecrire(nom, ambiance(nuit), 0.7)
        declares[nom] = {"sounds": [{"name": f"guetteur:{nom}", "stream": True, "volume": 0.3}]}
    pere_noel(declares)
    montagne(declares)
    sursauts(declares)
    noyee(declares)
    for nom, son in declares.items():
        if nom.startswith(("ambiance", "sursaut")):
            continue
        son["subtitle"] = f"subtitles.guetteur.{nom}"
    (SORTIE / "sounds.json").write_text(json.dumps(declares, indent=2) + "\n")
