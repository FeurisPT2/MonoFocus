#!/system/bin/sh
MODDIR="${0%/*}"
while [ "$(getprop sys.boot_completed)" != "1" ]; do
  sleep 2
done
sleep 2
sh "$MODDIR/apply_hosts.sh"
