#!/system/bin/sh
MODDIR="${0%/*}"
while [ "$(getprop sys.boot_completed)" != "1" ]; do
  sleep 2
done
sleep 2
sh "$MODDIR/install_apk.sh" 2>/dev/null || true
sh "$MODDIR/apply_hosts.sh"
