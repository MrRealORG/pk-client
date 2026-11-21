#!/bin/sh
# Generates PK's own key and mouse click sounds with ffmpeg (no samples from any other mod).
# creamy: soft low "thock"; clicky: bright short tick; mouse: small dry click.
set -e
D=src/main/resources/assets/pk-client/sounds/keys
gen() { # name freq decay noise_amt noise_decay len lowpass
  ffmpeg -loglevel error -y -f lavfi -i "aevalsrc='0.55*sin(2*PI*$2*t)*exp(-$3*t)+$4*(random(0)*2-1)*exp(-$5*t)':s=44100:d=$6" \
    -af "lowpass=f=$7,highpass=f=60,afade=t=in:d=0.002,volume=1.4" -ac 1 -c:a libvorbis -q:a 4 "$D/$1.ogg"
}
gen creamy_1 170 60 0.45 140 0.10 2400
gen creamy_2 190 55 0.40 120 0.10 2200
gen creamy_3 155 65 0.50 150 0.10 2600
gen creamy_4 205 58 0.42 130 0.10 2300
gen creamy_space 120 40 0.40 90 0.14 1800
gen clicky_1 1900 120 0.60 260 0.06 9000
gen clicky_2 2100 130 0.55 280 0.06 9000
gen clicky_3 1750 110 0.60 250 0.06 8500
gen clicky_space 900 80 0.55 200 0.08 7000
gen mouse_1 2600 220 0.50 400 0.04 7000
gen mouse_2 2300 240 0.45 420 0.04 6500
