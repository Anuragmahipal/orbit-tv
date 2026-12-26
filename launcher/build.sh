#!/usr/bin/env bash
# Builds orbit.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
set -euo pipefail
cd "$(dirname "$0")/app"; T=../../tools; BT=$T/android-15; J=$T/android-34/android.jar; O=../build; K=../orbit.keystore
rm -rf $O; mkdir -p $O/cls $O/dex
if [ ! -f assets/orbit.json ]; then cp ../orbit.example.json assets/orbit.json; fi
[ -f $K ] || keytool -genkeypair -keystore $K -storepass orbit-home -alias orbit -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Orbit" 2>/dev/null
$BT/aapt2 compile --dir res -o $O/res.zip
$BT/aapt2 link -I $J --manifest AndroidManifest.xml -A assets -o $O/u.apk $O/res.zip
javac -nowarn --release 11 -cp $J -d $O/cls $(find src -name '*.java') -Xdiags:compact || { echo 'COMPILE FAILED, nothing installed'; exit 1; }
$BT/d8 --release --min-api 30 --lib $J --output $O/dex $(find $O/cls -name '*.class')
python3 -c "import zipfile,sys; zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED).write(sys.argv[2],'classes.dex')" $O/u.apk $O/dex/classes.dex
$BT/zipalign -f 4 $O/u.apk $O/a.apk
$BT/apksigner sign --ks $K --ks-pass pass:orbit-home --out ../orbit.apk $O/a.apk
ls -la ../orbit.apk
