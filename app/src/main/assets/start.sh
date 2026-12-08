#!/system/bin/sh
set -eu
umask 077
PKG=com.kumarsujita6.kintlineplus
DIR=${0%/*}
BASE=/data/local/tmp/kintlineplus
UNDO=$BASE-undo.sh
if pidof kintline_engine >/dev/null; then echo "Stop the original Kintline engine first."; exit 1; fi
if pidof kintlineplus_eng >/dev/null; then echo "Kintline Plus is already running."; exit 0; fi
if [ -f "$UNDO" ]; then sh "$UNDO" && rm -f "$UNDO" || exit 1; fi
APK=$(pm path "$PKG" | head -n1 | cut -d: -f2)
[ -r "$APK" ] || { echo "Open the installed app first."; exit 1; }
cp "$APK" "$BASE-engine.apk.new"
chmod 0444 "$BASE-engine.apk.new"
mv "$BASE-engine.apk.new" "$BASE-engine.apk"
cat > "$BASE-run.sh" <<'GUARD'
#!/system/bin/sh
BASE=/data/local/tmp/kintlineplus
CLASSPATH=$BASE-engine.apk app_process /system/bin --nice-name=kintlineplus_eng com.kumarsujita6.kintlineplus.engine.Main "$1"
if [ -f "$BASE-undo.sh" ]; then sh "$BASE-undo.sh" && rm -f "$BASE-undo.sh"; fi
GUARD
setsid sh "$BASE-run.sh" "$DIR" </dev/null >"$BASE-engine.log" 2>&1 &
sleep 1
if pidof kintlineplus_eng >/dev/null; then echo "Kintline Plus engine started."; else cat "$BASE-engine.log"; exit 1; fi
