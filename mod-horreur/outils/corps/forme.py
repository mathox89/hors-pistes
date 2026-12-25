"""Dialogue avec corps.frag : distances, matières et couleurs ; et passage de la surface implicite à un maillage."""
import json
import subprocess
import tempfile
from pathlib import Path

import numpy as np

ICI = Path(__file__).resolve().parent


class Forme:
    def __init__(self, qui, variante=0):
        self.dossier = tempfile.TemporaryDirectory()
        self.p = subprocess.Popen(["node", ICI / "evaluer.js", str(qui), str(variante)], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True)
        self._attendre("pret")

    def _attendre(self, mot):
        ligne = self.p.stdout.readline().strip()
        if ligne != mot:
            raise RuntimeError(ligne + self.p.stdout.read())

    def _demander(self, **requete):
        sortie = f"{self.dossier.name}/r"
        self.p.stdin.write(json.dumps(dict(requete, sortie=sortie)) + "\n")
        self.p.stdin.flush()
        self._attendre("ok")
        return np.fromfile(sortie, "<f4")

    def fermer(self):
        self.p.stdin.close()
        self.p.wait()

    def blocs(self, origines, maille, cote):
        return self._demander(blocs=np.asarray(origines, float).tolist(), maille=maille, cote=cote).reshape(-1, cote, cote, cote).transpose(0, 3, 2, 1)

    def _points(self, mode, P, N=None):
        def ecrire(nom, a):
            np.c_[a, np.ones(len(a))].astype("<f4").tofile(f"{self.dossier.name}/{nom}")
            return f"{self.dossier.name}/{nom}"
        return self._demander(mode=mode, points=ecrire("p", P), normales=N is not None and ecrire("n", N)).reshape(-1, 4)

    def distance(self, P):
        r = self._points(1, P)
        return r[:, 0], r[:, 1].round().astype(int)

    def couleur(self, P, N):
        r = self._points(2, P, N)
        return r[:, :3], r[:, 3].round().astype(int)

    def volume(self, bas, haut, maille, cote=32):
        """Grille dense des distances ; seuls les blocs que la surface traverse sont calculés finement."""
        bas, haut = np.asarray(bas, float), np.asarray(haut, float)
        pas = maille * cote
        n = np.ceil((haut - bas) / pas).astype(int)
        # Un premier passage grossier : quatre points par arête de bloc.
        k = 4
        G = np.stack(np.meshgrid(*[np.arange(m * k) for m in n], indexing="ij"), -1).reshape(-1, 3)
        centres = bas + (G + 0.5) * pas / k
        d = self.distance(centres)[0].reshape(*(n * k))
        proche = np.abs(d) < pas / k * 1.25
        proche = proche.reshape(n[0], k, n[1], k, n[2], k).any((1, 3, 5))
        V = np.repeat(np.repeat(np.repeat(np.where(d < 0, -1.0, 1.0).astype("f4"), cote // k, 0), cote // k, 1), cote // k, 2)
        I = np.argwhere(proche)
        for i in range(0, len(I), 64):
            for (a, b, c), v in zip(I[i:i + 64], self.blocs(bas + I[i:i + 64] * pas, maille, cote)):
                V[a * cote:(a + 1) * cote, b * cote:(b + 1) * cote, c * cote:(c + 1) * cote] = v
        return np.nan_to_num(V, nan=1.0), len(I)
