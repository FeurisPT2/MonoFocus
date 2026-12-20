#!/system/bin/sh
MODDIR="${0%/*}"
while [ "$(getprop sys.boot_completed)" != "1" ]; do
  sleep 2
done
sleep 2
CONFIG_DIR="/data/adb/monofocus"
mkdir -p "$CONFIG_DIR"
if [ -f "$MODDIR/apply_hosts.sh" ]; then
  cp -f "$MODDIR/apply_hosts.sh" "$CONFIG_DIR/apply_hosts.sh"
  chmod 0755 "$CONFIG_DIR/apply_hosts.sh"
fi
sh "$MODDIR/install_apk.sh" 2>/dev/null || true
sh "$MODDIR/apply_hosts.sh"
