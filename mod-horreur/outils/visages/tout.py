"""Les cinq images de chaque jumpscare : il fixe, il ouvre la bouche, il hurle, il secoue la tête, il se jette sur le joueur.

Usage : python3 outils/visages/tout.py [numéros] (Node, Playwright et Chromium, ffmpeg, numpy, Pillow)
"""
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ICI = Path(__file__).resolve().parent
SORTIE = ICI.parent.parent / "src/main/resources/assets/guetteur/textures/gui/visages"
COTE = 720
# ouverture, lacet, tangage, roulis, distance, élan du flou
POSES = ((0.0, 0.0, 0.10, 0.0, 5.4, 0.0), (0.5, 0.10, 0.02, 0.10, 4.9, 0.02), (1.0, 0.14, -0.04, 0.13, 4.6, 0.03),
         (0.85, -0.16, 0.03, -0.17, 4.5, 0.045), (1.18, 0.03, -0.12, -0.05, 4.0, 0.08))
RECUL = (0, 0.45, 0.55, 0.35, 0.1, 0)


def rendre(travail):
    qui, k = travail
    ouvre, lacet, tangage, roulis, pres, elan = POSES[k]
    sens = -1 if qui % 2 else 1
    with tempfile.TemporaryDirectory() as d:
        brut = f"{d}/b.png"
        subprocess.run(["node", ICI / "rendre.js", brut, str(qui), str(COTE), str(COTE), "2", str(ouvre), str(lacet * sens), str(tangage), str(roulis * sens),
                        str(pres + RECUL[qui]), "0", "0"], check=True, stdout=subprocess.DEVNULL)
        subprocess.run([sys.executable, "-B", ICI / "finir.py", brut, SORTIE / f"{qui}_{k}.png", str(qui * 10 + k), str(elan)], check=True)
    (SORTIE / f"{qui}_{k}.png.mcmeta").write_text('{"texture": {"blur": true, "clamp": true}}\n')


if __name__ == "__main__":
    SORTIE.mkdir(parents=True, exist_ok=True)
    choix = [int(a) for a in sys.argv[1:]] or range(6)
    with ThreadPoolExecutor(3) as p:
        list(p.map(rendre, [(q, k) for q in choix for k in range(5)]))
