# Lance chaque écran sur l'émulateur (format d'un téléphone 720x1440) et le photographie.
adb shell wm size 720x1440
adb shell wm density 320
adb shell settings put secure immersive_mode_confirmations confirmed
adb install -r out/DrumOMB.apk

# Quelques rythmes d'exemple (vides) pour voir la liste et les étiquettes.
printf 'DST1\000\000\000\170' > /tmp/s.dat
head -c 40 /dev/zero >> /tmp/s.dat
adb push /tmp/s.dat /data/local/tmp/s.dat
for r in "aaa111|Salegy Mahafaly|120|6/8|Salegy|Festif" "bbb222|Slow rock|72|4/4|Rock|Calme" "ccc333|Afindrafindrao|136|6/8|Traditionnel|Festif"; do
  IFS='|' read -r id name bpm sig genre mood <<< "$r"
  printf 'name=%s\nbpm=%s\nsig=%s\ngenre=%s\nmood=%s\n' "$name" "$bpm" "$sig" "$genre" "$mood" > /tmp/m.meta
  adb push /tmp/m.meta /data/local/tmp/m.meta
  adb shell "run-as mg.onemanband mkdir -p files/styles"
  adb shell "run-as mg.onemanband cp /data/local/tmp/s.dat files/styles/$id.dat"
  adb shell "run-as mg.onemanband cp /data/local/tmp/m.meta files/styles/$id.meta"
done

for i in $(seq 100 399); do
  printf 'name=Rythme %s\nbpm=110\nsig=4/4\ngenre=Test\n' "$i" > /tmp/m.meta
  adb push /tmp/m.meta /data/local/tmp/m.meta >/dev/null
  adb shell "run-as mg.onemanband cp /data/local/tmp/s.dat files/styles/t$i.dat; run-as mg.onemanband cp /data/local/tmp/m.meta files/styles/t$i.meta"
done

for s in live quick library kits mixer grid settings drawer studio stage; do
  adb shell am force-stop mg.onemanband
  adb shell am start -W -n mg.onemanband/.MainActivity --es screen $s --ez play true
  sleep 6
  adb exec-out screencap -p > out/$s.png
done

# Étiquettes réutilisables, puis écoute d'un rythme et d'un kit depuis la liste.
for s in labels library kits; do
  adb shell am force-stop mg.onemanband
  adb shell am start -W -n mg.onemanband/.MainActivity --es screen $s
  sleep 5
  if [ $s != labels ]; then adb shell input tap 60 592; sleep 3; fi
  adb exec-out screencap -p > out/$s-essai.png
done

# Studio : REC, décompte, quelques frappes.
adb shell am force-stop mg.onemanband
adb shell am start -W -n mg.onemanband/.MainActivity --es screen studio
sleep 4
adb shell input tap 75 1224
sleep 3
for t in "110 760" "330 760" "110 760" "530 870" "330 760" "110 990"; do adb shell input tap $t; done
sleep 2
adb exec-out screencap -p > out/studio-essai.png

# Arrangement : nouvelle chanson puis fermeture de la fiche.
adb shell am force-stop mg.onemanband
adb shell am start -W -n mg.onemanband/.MainActivity --es screen arrange
sleep 4
adb shell input keyevent 4
sleep 2
adb exec-out screencap -p > out/arrange.png
adb shell input swipe 40 590 40 900 900
sleep 2
adb exec-out screencap -p > out/arrange-glisse.png

# Touches au hasard pour débusquer les plantages.
adb shell am force-stop mg.onemanband
adb shell am start -W -n mg.onemanband/.MainActivity
sleep 4
adb shell monkey -p mg.onemanband -s 7 --throttle 60 --pct-touch 85 --pct-motion 15 1500 > out/monkey.log 2>&1
adb logcat -d -b crash > out/crash.log
