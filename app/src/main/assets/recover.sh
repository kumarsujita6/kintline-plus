#!/system/bin/sh
set -eu
BASE=/data/local/tmp/kintlineplus
pids=$(pidof kintlineplus_eng || true)
[ -z "$pids" ] || kill -TERM $pids
i=0
while pidof kintlineplus_eng >/dev/null && [ "$i" -lt 8 ]; do sleep 1; i=$((i+1)); done
pids=$(pidof kintlineplus_eng || true)
[ -z "$pids" ] || kill -KILL $pids
sleep 2
if [ -f "$BASE-undo.sh" ]; then sh "$BASE-undo.sh" && rm -f "$BASE-undo.sh"; fi
echo "Kintline Plus stopped. Current display settings:"
wm size
wm density
