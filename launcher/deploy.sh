#!/usr/bin/env bash
# Builds Orbit, installs it on the TV and opens it. It does not change which app the Home button opens.
# The TV's address comes from ../tv.txt (one line, like 192.168.1.20:5555) or from the TV variable.
set -euo pipefail; cd "$(dirname "$0")"
T=${TV:-$(cat ../tv.txt 2>/dev/null || true)}; [ -n "$T" ] || { echo "Put the TV's address in tv.txt first"; exit 1; }
./build.sh; A=../tools/platform-tools/adb; $A connect "$T"; $A -s "$T" push orbit.apk /data/local/tmp/orbit.apk >/dev/null
r=$($A -s "$T" shell pm install -r /data/local/tmp/orbit.apk 2>&1 || true)
if echo "$r" | grep -qi "not enough space\|INSUFFICIENT_STORAGE"; then
  # Android keeps a tenth of the storage free and refuses installs below that. Lower the limit for this one install, then put it back.
  old=$($A -s "$T" shell settings get global sys_storage_threshold_max_bytes | tr -d '\r')
  r=$($A -s "$T" shell 'settings put global sys_storage_threshold_max_bytes 40000000; pm install -r /data/local/tmp/orbit.apk' 2>&1 || true)
  if [ "$old" = null ]; then $A -s "$T" shell settings delete global sys_storage_threshold_max_bytes >/dev/null; else $A -s "$T" shell settings put global sys_storage_threshold_max_bytes "$old"; fi
fi
$A -s "$T" shell rm -f /data/local/tmp/orbit.apk; echo "$r"; echo "$r" | grep -q Success || exit 1
$A -s "$T" shell 'am force-stop tv.orbit.home; am start -n tv.orbit.home/.Home' >/dev/null
