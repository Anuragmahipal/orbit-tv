#!/usr/bin/env bash
# Downloads Google's Android tools into tools/ (about 300 MB unpacked). Linux and macOS.
# By using them you accept the Android SDK licence: https://developer.android.com/studio/terms
set -euo pipefail; cd "$(dirname "$0")"; mkdir -p tools; cd tools
case "$(uname -s)" in Linux) os=linux; bt=linux;; Darwin) os=darwin; bt=macosx;; *) echo "Use Linux, macOS, or WSL on Windows"; exit 1;; esac
get() { [ -d "$2" ] && { echo "$2 is already here"; return; }; curl -fL --progress-bar -o t.zip "https://dl.google.com/android/repository/$1"; python3 - <<'P'
import os, zipfile
z = zipfile.ZipFile("t.zip")
for i in z.infolist():
    p = z.extract(i); m = i.external_attr >> 16
    if m & 0o111 and not i.is_dir(): os.chmod(p, 0o755)
P
rm t.zip; }
get platform-tools-latest-$os.zip platform-tools
get build-tools_r35_$bt.zip android-15
get platform-34-ext7_r03.zip android-34
command -v javac >/dev/null && command -v keytool >/dev/null || echo "Still needed: a Java JDK, version 17 or newer"
python3 -c "import PIL" 2>/dev/null || echo "Only for photos: Python's Pillow (pip install pillow)"
echo "Done"
