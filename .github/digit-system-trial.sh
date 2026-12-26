set -x
mkdir -p out
adb root; sleep 5; adb wait-for-device
adb shell setprop persist.sys.locale ar-SA
adb reboot; sleep 15; adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
sleep 20; adb root; sleep 5; adb wait-for-device
adb shell getprop persist.sys.locale
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0; done
P=org.totschnig.myexpenses.debug
find apks -name '*.apk'
for a in $(find apks -name '*.apk'); do adb install -r -t "$a" || exit 1; done
adb logcat -c
adb shell am instrument -w -e class org.totschnig.myexpenses.test.screenshots.DigitSystemTrialTest $P.test/org.totschnig.myexpenses.MyTestRunner | tee out/result.txt
adb pull /data/data/$P/files/shots out/ || true
adb logcat -d '*:W' > out/logcat.txt
adb logcat -d -s System.out | grep DIGITS
set +x
for f in out/shots/*.png; do echo "PNG $(basename $f) $(base64 -w0 $f)"; done
grep -q '^OK (' out/result.txt
