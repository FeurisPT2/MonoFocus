#!/system/bin/sh
MODDIR="${0%/*}"
mkdir -p /data/adb/monofocus
if [ -f "$MODDIR/hosts/tiktok.hosts" ] && [ ! -f /data/adb/monofocus/tiktok.hosts ]; then
  cp -f "$MODDIR/hosts/tiktok.hosts" /data/adb/monofocus/tiktok.hosts
fi
