# Lance chaque écran sur l'émulateur (format d'un téléphone 720x1440) et le photographie.
adb shell wm size 720x1440
adb shell wm density 320
adb shell settings put secure immersive_mode_confirmations confirmed
adb install -r out/DrumOMB.apk
for s in live library grid mixer settings; do
  adb shell am force-stop mg.onemanband
  adb shell am start -W -n mg.onemanband/.MainActivity --es screen $s --ez play true
  sleep 6
  adb exec-out screencap -p > out/$s.png
done
adb logcat -d -b crash > out/crash.log
