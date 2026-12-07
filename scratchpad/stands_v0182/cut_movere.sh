# The awakening's six pieces of the user's clip: sh cut_movere.sh <ffmpeg> <movere_crus_whole.ogg>
FF="$1"; IN="$2"
cut() { "$FF" -y -loglevel error -i "$IN" -af "atrim=$2:$3,asetpts=PTS-STARTPTS,afade=t=in:d=0.06,afade=t=out:st=$4:d=$5" -ac 1 -c:a libvorbis -q:a 4 src/main/resources/assets/projecthero/sounds/stand/tusk/movere_crus_$1.ogg; }
cut 1 0.0 2.65 2.35 0.3
cut 2 2.72 5.2 2.2 0.28
cut 3 5.2 7.72 2.2 0.32
cut 4 11.55 14.2 2.25 0.4
cut 5 7.72 10.6 2.3 0.58
cut 6 14.15 16.77 2.4 0.22
