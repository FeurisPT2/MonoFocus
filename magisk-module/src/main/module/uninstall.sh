#!/system/bin/sh
# Only revert package suspensions recorded for this installation and owner UID.
DIR=/data/adb/monofocus

wait_for_pm() {
  i=0
  while [ "$(getprop sys.boot_completed 2>/dev/null)" != "1" ] && [ "$i" -lt 30 ]; do
    sleep 2
    i=$((i + 1))
  done
}

# Wait briefly if any suspension markers exist so PackageManagerService is ready.
HAS_MARKERS=0
for pkg in com.ss.android.ugc.trill com.zhiliaoapp.musically com.ss.android.ugc.trill.go com.zhiliaoapp.musically.go com.ss.android.ugc.aweme; do
  if [ -f "$DIR/suspended.$pkg" ]; then
    HAS_MARKERS=1
    break
  fi
done
if [ "$HAS_MARKERS" = "1" ]; then
  wait_for_pm
fi

package_uid_matches() {
  pkg="$1"
  expected="$2"
  if out="$(pm list packages -U --user 0 "$pkg" 2>/dev/null)" && [ -n "$out" ]; then
    printf '%s\n' "$out" | grep -Fxq "package:$pkg uid:$expected"
    return $?
  fi
  if out="$(dumpsys package "$pkg" 2>/dev/null)" && [ -n "$out" ]; then
    printf '%s\n' "$out" | grep -Eq "(userId|appId)=$expected([^0-9]|$)"
    return $?
  fi
  # Package manager unreachable: signal failure (2) so marker is preserved.
  return 2
}

for pkg in com.ss.android.ugc.trill com.zhiliaoapp.musically com.ss.android.ugc.trill.go com.zhiliaoapp.musically.go com.ss.android.ugc.aweme; do
  marker="$DIR/suspended.$pkg"
  [ -f "$marker" ] || continue
  uid="$(cat "$marker")"
  case "$uid" in 1[0-9][0-9][0-9][0-9]) ;; *) continue ;; esac
  package_uid_matches "$pkg" "$uid"
  match_rc=$?
  if [ "$match_rc" -eq 2 ]; then
    continue
  elif [ "$match_rc" -eq 0 ]; then
    pm unsuspend --user 0 "$pkg" || continue
  fi
  rm -f "$marker"
done

for tool in iptables ip6tables; do
  "$tool" -w 5 -S MONOFOCUS_UID >/dev/null 2>&1 || "$tool" -S MONOFOCUS_UID >/dev/null 2>&1 || continue
  "$tool" -w 5 -F MONOFOCUS_UID 2>/dev/null || "$tool" -F MONOFOCUS_UID
  while "$tool" -w 5 -D OUTPUT -j MONOFOCUS_UID 2>/dev/null || "$tool" -D OUTPUT -j MONOFOCUS_UID 2>/dev/null; do :; done
  "$tool" -w 5 -X MONOFOCUS_UID 2>/dev/null || "$tool" -X MONOFOCUS_UID
done

if [ -d "$DIR" ]; then
  printf 'HOSTS_ENABLED=0\nBLOCK_ACTIVE=0\n' > "$DIR/config.env"
  if [ -f "$DIR/apply_hosts.sh" ]; then sh "$DIR/apply_hosts.sh"; fi
  rm -f "$DIR/apply_hosts.sh" "$DIR/tiktok.hosts" "$DIR/apk_installed_version" "$DIR/config.env"
fi
