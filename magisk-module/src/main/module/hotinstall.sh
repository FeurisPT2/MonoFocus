#!/system/bin/sh
MODDIR="${0%/*}"
CONFIG_DIR="/data/adb/monofocus"

mkdir -p "$CONFIG_DIR"
if [ -f "$MODDIR/apply_hosts.sh" ]; then
  cp -f "$MODDIR/apply_hosts.sh" "$CONFIG_DIR/apply_hosts.sh"
  chmod 0755 "$CONFIG_DIR/apply_hosts.sh"
fi

if [ -f "$MODDIR/install_apk.sh" ]; then
  sh "$MODDIR/install_apk.sh" 2>/dev/null || true
fi

if [ -f "$MODDIR/apply_hosts.sh" ]; then
  sh "$MODDIR/apply_hosts.sh"
fi
