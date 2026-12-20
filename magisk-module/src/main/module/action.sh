#!/system/bin/sh
MODDIR="${0%/*}"
CONFIG_DIR="/data/adb/monofocus"
CONFIG_FILE="$CONFIG_DIR/config.env"

mkdir -p "$CONFIG_DIR"

echo "=== MonoFocus Root Action ==="

# 1. Always perform emergency unsuspend for TikTok/Douyin packages.
for pkg in \
  com.ss.android.ugc.trill \
  com.zhiliaoapp.musically \
  com.ss.android.ugc.trill.go \
  com.zhiliaoapp.musically.go \
  com.ss.android.ugc.aweme
do
  pm unsuspend --user 0 "$pkg" 2>/dev/null && rm -f "$CONFIG_DIR/suspended.$pkg"
done
echo "- Ensured TikTok/Douyin packages are unsuspended."

# 2. Toggle HOSTS_ENABLED and re-apply dynamic hosts immediately.
HOSTS_ENABLED=1
BLOCK_ACTIVE=1
if [ -f "$CONFIG_FILE" ]; then
  grep -qx 'HOSTS_ENABLED=0' "$CONFIG_FILE" && HOSTS_ENABLED=0
  grep -qx 'BLOCK_ACTIVE=0' "$CONFIG_FILE" && BLOCK_ACTIVE=0
fi

if [ "$HOSTS_ENABLED" = "1" ]; then
  NEW_ENABLED=0
  echo "- Disabling MonoFocus dynamic hosts..."
else
  NEW_ENABLED=1
  echo "- Enabling MonoFocus dynamic hosts..."
fi

printf 'HOSTS_ENABLED=%s\nBLOCK_ACTIVE=%s\n' "$NEW_ENABLED" "$BLOCK_ACTIVE" > "$CONFIG_FILE.$$" &&
  mv -f "$CONFIG_FILE.$$" "$CONFIG_FILE" || exit 1
sh "$MODDIR/apply_hosts.sh" || exit 1
echo "- Done (HOSTS_ENABLED=$NEW_ENABLED)."
