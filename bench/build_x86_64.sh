#!/bin/bash
# Builds a test-only x86_64 APK for the emulator: build_x86_64.sh OUT.apk (run from the repo root)
# Needs the Blood toolchain env, an unstripped copy lands in build/x64/libapp.sym.so.
set -e
W=build/x64; SDK=C:/Users/sonof/Android/Sdk; NDK=$SDK/ndk/27.1.12297006/toolchains/llvm/prebuilt/windows-x86_64
source /c/Users/sonof/.t3/scratch/2026-12-24-plan-out-how-to-rewrite-e9726fb5/toolchain/env.sh
CL=$(ls -d "$(dirname "$(command -v blood)")"/llvm/bin/clang.exe /c/Users/sonof/.t3/scratch/2026-12-24-plan-out-how-to-rewrite-e9726fb5/toolchain/llvm/bin/clang.exe 2>/dev/null | head -1)
if [ -z "$SKIP_IR" ]; then
  rm -rf $W/arm.ll $W/x86.ll $W/obj; mkdir -p $W/obj
  blood build pulse.main --emit ir --target android-arm64 -o $W/arm.ll
  python bench/retarget_x86_64.py $W/arm.ll $W/x86.ll
  find $W/x86.ll -type f -name '*.ll' | xargs -P 3 -I{} sh -c '"$0" --target=x86_64-linux-android28 -O3 -ffp-contract=off -Wno-override-module -ffunction-sections -fdata-sections -faddrsig -fPIC -c "$1" -o '$W'/obj/$(basename "$1" .ll).o' "$CL" {}
fi
rm -f $W/obj/c_*.o
for c in android/host/wrap_*.c; do
  "$CL" -O3 -std=c23 -DBLOOD_ANDROID_VIEW -fPIC -ffunction-sections --target=x86_64-unknown-linux-android28 --sysroot=$NDK/sysroot -I$W/arm.ll/native/p0000/android -I$W/arm.ll/native/p0000 -Iandroid -c $c -o $W/obj/c_$(basename $c .c).o &
done; wait
$NDK/bin/clang.exe --target=x86_64-linux-android28 -O2 -fPIC -c bench/x86_64_stub.c -o $W/obj/c_stub.o
$NDK/bin/clang.exe --target=x86_64-linux-android28 -shared -Wl,-soname,libapp.so -Wl,--gc-sections -Wl,-z,now -Wl,-z,max-page-size=16384 -Wl,--no-undefined $W/obj/*.o -landroid -llog -lm -ldl -o $W/libapp.sym.so
$NDK/bin/llvm-strip.exe -s $W/libapp.sym.so -o $W/libapp.so
J=/c/Users/sonof/Android/jdk/jdk-17.0.21+9/bin; AJAR=$SDK/platforms/android-36/android.jar
rm -rf $W/classes $W/dex; mkdir -p $W/classes $W/dex
$J/javac -nowarn --release 11 -cp $AJAR -d $W/classes android/java/org/bloodlang/ui/*.java android/java/com/harryawk/pulse/MainActivity.java
$J/java -cp $SDK/build-tools/36.0.0/lib/d8.jar com.android.tools.r8.D8 --release --min-api 28 --lib $AJAR --output $W/dex $(find $W/classes -name '*.class')
$SDK/build-tools/36.0.0/aapt2.exe compile --dir android/res -o $W/res.zip
$SDK/build-tools/36.0.0/aapt2.exe link -o $W/un.apk -I $AJAR --manifest android/AndroidManifest.xml --auto-add-overlay $W/res.zip
python -c "import sys,zipfile as z; o=z.ZipFile(sys.argv[1],'a'); o.write(sys.argv[2],'classes.dex',z.ZIP_DEFLATED); o.write(sys.argv[3],'lib/x86_64/libapp.so',z.ZIP_STORED); o.close()" $W/un.apk $W/dex/classes.dex $W/libapp.so
$SDK/build-tools/36.0.0/zipalign.exe -p -f 4 $W/un.apk "$1"
$J/java -jar $SDK/build-tools/36.0.0/lib/apksigner.jar sign --ks $W/dbg.p12 --ks-pass pass:android "$1"
ls -l $W/libapp.so "$1"
