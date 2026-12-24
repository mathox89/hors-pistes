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
    for nom, son in declares.items():
        if nom.startswith("ambiance"):
            continue
        son["subtitle"] = f"subtitles.guetteur.{nom}"
    (SORTIE / "sounds.json").write_text(json.dumps(declares, indent=2) + "\n")
