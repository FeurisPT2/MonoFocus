#!/system/bin/sh
CONFIG_DIR="/data/adb/monofocus"
CONFIG_FILE="$CONFIG_DIR/config.env"
HOSTS_SRC="$MODPATH/hosts/tiktok.hosts"

ui_print "- Installing MonoFocus Systemless Hosts & Root Companion (v0.1.1)"

mkdir -p "$CONFIG_DIR"

if [ ! -f "$CONFIG_FILE" ]; then
  cat << 'EOF' > "$CONFIG_FILE"
HOSTS_ENABLED=1
BLOCK_ACTIVE=1
EOF
fi

if [ -f "$HOSTS_SRC" ]; then
  cp -f "$HOSTS_SRC" "$CONFIG_DIR/tiktok.hosts"
fi

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/apply_hosts.sh" 0 0 0755
set_perm "$MODPATH/install_apk.sh" 0 0 0755

if [ "$BOOTMODE" = "true" ] && [ -f "$MODPATH/apk/MonoFocus.apk" ]; then
  ui_print "- Installing bundled MonoFocus APK..."
  sh "$MODPATH/install_apk.sh" || ui_print "! APK install will be retried on next boot."
elif [ -f "$MODPATH/apk/MonoFocus.apk" ]; then
  ui_print "- Bundled MonoFocus APK will be installed automatically on next boot."
fi

ui_print "- Done. Enable MonoFocus in LSPosed Manager if using root hooks."
