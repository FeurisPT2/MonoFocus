#!/system/bin/sh
MODDIR="${0%/*}"
CONFIG_DIR="/data/adb/monofocus"
CONFIG_FILE="$CONFIG_DIR/config.env"
BLOCKLIST="$CONFIG_DIR/tiktok.hosts"
ACTIVE_HOSTS="$CONFIG_DIR/hosts.active"
BASE_HOSTS="/system/etc/hosts"
MARKER_START="# >>> MONOFOCUS START"
MARKER_END="# <<< MONOFOCUS END"

mkdir -p "$CONFIG_DIR"

HOSTS_ENABLED=1
BLOCK_ACTIVE=1
if [ -f "$CONFIG_FILE" ]; then
  . "$CONFIG_FILE"
fi

if [ ! -f "$BLOCKLIST" ] && [ -f "$MODDIR/hosts/tiktok.hosts" ]; then
  cp -f "$MODDIR/hosts/tiktok.hosts" "$BLOCKLIST"
fi

# Strip previous MonoFocus block while keeping existing entries (e.g. AdAway) intact.
TMP_BASE="$CONFIG_DIR/hosts.base.tmp"
if [ -f "$ACTIVE_HOSTS" ]; then
  SOURCE_HOSTS="$ACTIVE_HOSTS"
else
  SOURCE_HOSTS="$BASE_HOSTS"
fi

awk -v s="$MARKER_START" -v e="$MARKER_END" '
  $0 == s { skip = 1; next }
  $0 == e { skip = 0; next }
  !skip { print }
' "$SOURCE_HOSTS" > "$TMP_BASE"

TMP_OUT="$CONFIG_DIR/hosts.out.tmp"
cat "$TMP_BASE" > "$TMP_OUT"

if [ "$HOSTS_ENABLED" = "1" ] && [ "$BLOCK_ACTIVE" = "1" ] && [ -f "$BLOCKLIST" ]; then
  printf '\n%s\n' "$MARKER_START" >> "$TMP_OUT"
  cat "$BLOCKLIST" >> "$TMP_OUT"
  printf '%s\n' "$MARKER_END" >> "$TMP_OUT"
fi

# Overwrite in place so an existing bind mount keeps the same inode and updates live.
cat "$TMP_OUT" > "$ACTIVE_HOSTS"
rm -f "$TMP_OUT" "$TMP_BASE"
chmod 0644 "$ACTIVE_HOSTS"
chcon u:object_r:system_file:s0 "$ACTIVE_HOSTS" 2>/dev/null || true

# Bind-mount dynamically without stacking mounts or rebooting.
if ! grep -q " $BASE_HOSTS " /proc/mounts 2>/dev/null; then
  mount -o bind "$ACTIVE_HOSTS" "$BASE_HOSTS" 2>/dev/null || true
fi

# Best-effort DNS cache flush.
ndc resolver flushdefaultif 2>/dev/null || true
ndc resolver clearnetdns 2>/dev/null || true
