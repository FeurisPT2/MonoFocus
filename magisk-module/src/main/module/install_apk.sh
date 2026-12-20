#!/system/bin/sh
MODDIR="${0%/*}"
CONFIG_DIR="/data/adb/monofocus"
MARKER_FILE="$CONFIG_DIR/apk_installed_version"
APK_PATH="$MODDIR/apk/MonoFocus.apk"
PKG_NAME="com.monofocus.app"
TARGET_VERSION="$(sed -n 's/^versionCode=//p' "$MODDIR/module.prop")"
case "$TARGET_VERSION" in ""|*[!0-9]*) exit 1 ;; esac

log_msg() {
  if command -v ui_print >/dev/null 2>&1; then
    ui_print "$1"
  else
    echo "$1"
  fi
}

[ -f "$APK_PATH" ] || exit 0
mkdir -p "$CONFIG_DIR"

INSTALLED_VER=""
if [ -f "$MARKER_FILE" ]; then
  INSTALLED_VER="$(cat "$MARKER_FILE" 2>/dev/null)"
fi

# Skip re-install on boot if the same version marker exists and the app is still installed.
if [ "$INSTALLED_VER" = "$TARGET_VERSION" ] && pm path "$PKG_NAME" >/dev/null 2>&1; then
  exit 0
fi

APK_SIZE="$(wc -c < "$APK_PATH" 2>/dev/null | tr -d ' \r\n')"
OUT=""

if [ -n "$APK_SIZE" ] && [ "$APK_SIZE" -gt 0 ] 2>/dev/null; then
  OUT="$(pm install -r -S "$APK_SIZE" < "$APK_PATH" 2>&1)"
  RC=$?
else
  RC=1
fi

if [ "$RC" -ne 0 ]; then
  TMP_DIR="$(mktemp -d /data/local/tmp/MonoFocus.XXXXXX)" || exit 1
  trap 'rm -rf "$TMP_DIR"' EXIT
  chmod 0755 "$TMP_DIR" || exit 1
  TMP_APK="$TMP_DIR/MonoFocus.apk"
  cp "$APK_PATH" "$TMP_APK" || exit 1
  chmod 0644 "$TMP_APK" || exit 1
  OUT="$(pm install -r "$TMP_APK" 2>&1)"
  RC=$?
fi

if [ "$RC" -eq 0 ]; then
  printf '%s\n' "$TARGET_VERSION" > "$MARKER_FILE"
  log_msg "- MonoFocus APK (build $TARGET_VERSION) installed successfully."
  exit 0
fi

case "$OUT" in
  *INSTALL_FAILED_UPDATE_INCOMPATIBLE*)
    log_msg "! MonoFocus APK signature differs from installed copy (e.g. old debug APK)."
    log_msg "! Uninstall existing MonoFocus manually, then reboot or reinstall this module."
    ;;
  *)
    log_msg "! Could not install MonoFocus APK automatically: $OUT"
    ;;
esac
exit 1
