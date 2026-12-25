S=$1;OUT=$2
(g=11; for i in 1 2 3; do ffmpeg -v error -y -i out/$S.tmp.wav -af "volume=${g}dB,alimiter=limit=0.72:level=0:attack=3:release=60" -ar 48000 out/$S.wav; l=$(ffmpeg -hide_banner -i out/$S.wav -af loudnorm=print_format=summary -f null - 2>&1 | grep "Input Integrated" | grep -o "\-[0-9.]*"); echo "$g dB -> $l LUFS"; g=$(python3 -c "print(round($g+(-14.6-($l)),2))"); done) &
for k in 0 1 2 3; do node render.js ${3:-nouvelan} $S render $k 4 & done; wait
for k in 0 1 2 3; do echo "file '$S.$k.mp4'"; done > out/l.txt
ffmpeg -v error -y -f concat -safe 0 -i out/l.txt -i out/$S.wav -map 0:v -map 1:a -c:v copy -c:a aac -b:a 256k -shortest -movflags +faststart "$OUT"
