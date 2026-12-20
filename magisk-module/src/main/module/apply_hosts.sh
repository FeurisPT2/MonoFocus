#!/system/bin/sh
MODDIR="${0%/*}"
CONFIG_DIR="/data/adb/monofocus"
CONFIG_FILE="$CONFIG_DIR/config.env"
BLOCKLIST="$CONFIG_DIR/tiktok.hosts"
ACTIVE_HOSTS="$CONFIG_DIR/hosts.active"
BASE_HOSTS="/system/etc/hosts"
MARKER_START="# >>> MONOFOCUS START"
MARKER_END="# <<< MONOFOCUS END"

mkdir -p "$CONFIG_DIR" || exit 1

USE_NSENTER=0
if command -v nsenter >/dev/null 2>&1 && [ -r /proc/1/ns/mnt ]; then
  USE_NSENTER=1
fi

run_awk() {
  if command -v awk >/dev/null 2>&1; then
    awk "$@"
  elif [ -x /data/adb/magisk/busybox ]; then
    /data/adb/magisk/busybox awk "$@"
  elif [ -x /data/adb/ksu/bin/busybox ]; then
    /data/adb/ksu/bin/busybox awk "$@"
  elif [ -x /data/adb/ap/bin/busybox ]; then
    /data/adb/ap/bin/busybox awk "$@"
  else
    return 127
  fi
}

is_already_our_mount() {
  [ -f "$ACTIVE_HOSTS" ] || return 1
  ACTIVE_ID="$(stat -c '%d:%i' "$ACTIVE_HOSTS" 2>/dev/null || true)"
  if [ "$USE_NSENTER" = "1" ]; then
    BASE_ID="$(nsenter -t 1 -m -- stat -c '%d:%i' "$BASE_HOSTS" 2>/dev/null || stat -c '%d:%i' "$BASE_HOSTS" 2>/dev/null || true)"
  else
    BASE_ID="$(stat -c '%d:%i' "$BASE_HOSTS" 2>/dev/null || true)"
  fi
  if [ -n "$ACTIVE_ID" ] && [ -n "$BASE_ID" ]; then
    [ "$ACTIVE_ID" = "$BASE_ID" ]
    return $?
  fi
  return 1
}

HOSTS_ENABLED=1
BLOCK_ACTIVE=1
if [ -f "$CONFIG_FILE" ]; then
  grep -qx 'HOSTS_ENABLED=0' "$CONFIG_FILE" && HOSTS_ENABLED=0
  grep -qx 'BLOCK_ACTIVE=0' "$CONFIG_FILE" && BLOCK_ACTIVE=0
fi

if [ ! -f "$BLOCKLIST" ] && [ -f "$MODDIR/hosts/tiktok.hosts" ]; then
  cp -f "$MODDIR/hosts/tiktok.hosts" "$BLOCKLIST"
fi

# Strip previous MonoFocus block while keeping existing entries (e.g. AdAway) intact.
TMP_OUT="$(mktemp "$CONFIG_DIR/hosts.out.XXXXXX")" || exit 1
trap 'rm -f "$TMP_OUT"' EXIT
if [ -f "$ACTIVE_HOSTS" ] && is_already_our_mount; then
  run_awk -v s="$MARKER_START" -v e="$MARKER_END" '
    $0 == s { if (skip) exit 1; skip = 1; next }
    $0 == e { if (!skip) exit 1; skip = 0; next }
    !skip { print }
    END { if (skip) exit 1 }
  ' "$ACTIVE_HOSTS" > "$TMP_OUT" || exit 1
else
  {
    if [ "$USE_NSENTER" = "1" ]; then
      nsenter -t 1 -m -- cat "$BASE_HOSTS" 2>/dev/null || cat "$BASE_HOSTS"
    else
      cat "$BASE_HOSTS"
    fi
  } | run_awk -v s="$MARKER_START" -v e="$MARKER_END" '
    $0 == s { if (skip) exit 1; skip = 1; next }
    $0 == e { if (!skip) exit 1; skip = 0; next }
    !skip { print }
    END { if (skip) exit 1 }
  ' > "$TMP_OUT" || exit 1
fi

if [ "$HOSTS_ENABLED" = "1" ] && [ "$BLOCK_ACTIVE" = "1" ]; then
  [ -s "$BLOCKLIST" ] || exit 1
  printf '%s\n' "$MARKER_START" >> "$TMP_OUT" || exit 1
  run_awk '{print}' "$BLOCKLIST" >> "$TMP_OUT" || exit 1
  printf '%s\n' "$MARKER_END" >> "$TMP_OUT" || exit 1
elif ! is_already_our_mount; then
  # A disabled module must not cover another app's hosts mount.
  exit 0
fi

# Overwrite in place so an existing bind mount keeps the same inode and updates live.
if is_already_our_mount && cmp -s "$TMP_OUT" "$ACTIVE_HOSTS"; then exit 0; fi
cat "$TMP_OUT" > "$ACTIVE_HOSTS" || exit 1
chmod 0644 "$ACTIVE_HOSTS"
chcon u:object_r:system_file:s0 "$ACTIVE_HOSTS" 2>/dev/null || true

# Bind-mount dynamically in the global mount namespace without stacking mounts or rebooting.
if ! is_already_our_mount; then
  if [ "$USE_NSENTER" = "1" ]; then
    nsenter -t 1 -m -- mount -o bind "$ACTIVE_HOSTS" "$BASE_HOSTS" 2>/dev/null || mount -o bind "$ACTIVE_HOSTS" "$BASE_HOSTS" || exit 1
  else
    mount -o bind "$ACTIVE_HOSTS" "$BASE_HOSTS" || exit 1
  fi
fi

# Best-effort DNS cache flush.
ndc resolver flushdefaultif 2>/dev/null || true
ndc resolver clearnetdns 2>/dev/null || true
