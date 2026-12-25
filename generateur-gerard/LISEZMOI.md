# Générateur des vidéos de Gérard
- Dépendances : `npm i @napi-rs/canvas @fontsource/montserrat`, `pip install piper-tts scipy numpy`, ffmpeg.
- Voix (dans `../voices/{tom,upmc,siwis}-medium/`) : archives `vits-piper-fr_FR-*-medium` de la release `tts-models` de k2-fsa/sherpa-onnx.
- `mkdir out && python3 audio.py ep/nouvel-an.json` puis `bash fin.sh gerard-nouvel-an-2027 sortie.mp4`
- Miniature : `node render.js nouvelan gerard-nouvel-an-2027 thumb`
- Autre épisode : `entrainement` (`bash fin.sh gerard-entrainement sortie.mp4 entrainement`)
- Vidéo longue horizontale : `mur` (`bash fin.sh gerard-guerre-du-mur sortie.mp4 mur`)
- Pas terminés : `casque`, `valise`
- Voix : par défaut celles de la chaîne (edge-tts, `pip install edge-tts`, réseau vers speech.platform.bing.com). `"voix":"tom"` garde les anciennes voix locales.
- `lib.js` : personnages, objets, effets, textes. `nouvelan.js` : plans de l'épisode.
