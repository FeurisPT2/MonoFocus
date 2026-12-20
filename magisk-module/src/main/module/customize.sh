#!/system/bin/sh
CONFIG_DIR="/data/adb/monofocus"
CONFIG_FILE="$CONFIG_DIR/config.env"
HOSTS_SRC="$MODPATH/hosts/tiktok.hosts"

ui_print "- Installing MonoFocus Systemless Hosts & Root Companion"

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

if [ -f "$MODPATH/apply_hosts.sh" ]; then
  cp -f "$MODPATH/apply_hosts.sh" "$CONFIG_DIR/apply_hosts.sh"
  chmod 0755 "$CONFIG_DIR/apply_hosts.sh"
fi

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/apply_hosts.sh" 0 0 0755
set_perm "$MODPATH/install_apk.sh" 0 0 0755
set_perm "$MODPATH/hotinstall.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755

if [ "$BOOTMODE" = "true" ]; then
  export MODULE_HOT_INSTALL_REQUEST=true
  export MODULE_HOT_RUN_SCRIPT=hotinstall.sh

  if [ -f "$MODPATH/apk/MonoFocus.apk" ]; then
    ui_print "- Installing bundled MonoFocus APK..."
    sh "$MODPATH/install_apk.sh" || ui_print "! APK install will be retried on next boot."
  fi

  ui_print "- Applying dynamic systemless hosts live..."
  sh "$MODPATH/apply_hosts.sh" || ui_print "! Hosts activation will be retried on next boot."
  if [ "$KSU" = "true" ]; then
    ui_print "- Hot install requested (KernelSU): active immediately without reboot."
  else
    ui_print "- Live hosts & APK applied (ready to use immediately; reboot optional)."
  fi
elif [ -f "$MODPATH/apk/MonoFocus.apk" ]; then
  ui_print "- Bundled MonoFocus APK will be installed automatically on next boot."
fi

ui_print "- Done. Enable MonoFocus in LSPosed Manager if using root hooks."
