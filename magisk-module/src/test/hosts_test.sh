#!/bin/sh
# Run with sh from the project root. Only disposable copies are modified.
set -eu
source_dir=magisk-module/src/main/module
for script in "$source_dir"/*.sh "$source_dir"/META-INF/com/google/android/update-binary; do
  sh -n "$script"
done
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
# No host mount, namespaces, Android commands or elevated privileges in the test.
sed -e 's|^CONFIG_DIR=.*|CONFIG_DIR="."|' \
    -e 's|^BASE_HOSTS=.*|BASE_HOSTS="./hosts.active"|' \
    -e 's/^  USE_NSENTER=1/  USE_NSENTER=0/' \
    -e 's/^chcon .*/:/' -e 's/^ndc .*/:/' \
    -e '/^# Bind-mount dynamically/,$d' "$source_dir/apply_hosts.sh" > "$tmp/apply.sh"
cp "$source_dir/hosts/tiktok.hosts" "$tmp/tiktok.hosts"
cd "$tmp"
printf '127.0.0.1 localhost\n0.0.0.0 my.other.filter\n' > original
cp original hosts.active
sh apply.sh
grep -q '^0.0.0.0 tiktok.com$' hosts.active
grep -q '^:: tiktok.com$' hosts.active
cp hosts.active first
sh apply.sh
cmp first hosts.active
printf 'HOSTS_ENABLED=1\nBLOCK_ACTIVE=0\n' > config.env
sh apply.sh
cmp original hosts.active
printf '# >>> MONOFOCUS START\nkeep this line\n' >> hosts.active
cp hosts.active broken
if sh apply.sh; then exit 1; fi
cmp broken hosts.active
echo "Hosts tests passed"
