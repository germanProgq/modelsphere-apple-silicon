set -euo pipefail
cd "$(dirname "$0")"
source tools/classpath.sh
app="${APP:-$PWD/dist/ModelSphere.app}"
app="$(cd "$app" && pwd -P)"
res="$app/Contents/Resources"
jdk="$(/usr/libexec/java_home -v 25)"
mkdir -p build
out="$(mktemp -d "$PWD/build/test.XXXXXX")"
profile="$out/profile"
mkdir -p "$profile" "$out/classes"
touch "$profile/.smoke-profile"
if [[ -d "$app/Contents/_CodeSignature" ]]; then
    codesign --verify --strict --deep "$app"
else
    python3 tests/ReleaseTest.py "$app"
fi
test -f "$res/ModelSphere/DÉMARREZ.TXT" || { printf 'Missing French startup guide in the engine directory\n' >&2; exit 1; }
clang -O2 -fobjc-arc -dynamiclib -framework AppKit -I"$jdk/include" -I"$jdk/include/darwin" tests/HiddenWindow.m -o "$out/HiddenWindow.dylib"
"$jdk/bin/javac" -source 8 -target 8 -XDignore.symbol.file -Xlint:-options -proc:none -encoding UTF-8 -bootclasspath "$res/runtime/lib/rt.jar" -classpath "$res/Launcher.jar:$res/ModelSphere/modelsphere.jar" -d "$out/classes" tests/*.java
if [[ $# -gt 0 ]]; then
    test -f "$1"
    cp "$1" "$profile/test.sms"
    chmod u+w "$profile/test.sms"
fi
cd "$res/ModelSphere"
run_test() {
    "$res/runtime/bin/java" -Duser.home="$profile" -Dfile.encoding=UTF-8 -Dapple.awt.UIElement=true -Xss8m -Xmx2048m -XX:+UseG1GC -XX:MaxGCPauseMillis=16 -cp "$out/classes:$res/Launcher.jar:$cp_editor" "$@"
}
run_test -Djava.awt.headless=true ViewportTest
run_test -Djava.awt.headless=true ScreenTest
run_test -Djava.awt.headless=true org.modelsphere.jack.graphic.SurfaceTest
run_test -Djava.awt.headless=true org.modelsphere.jack.graphic.DragTest
run_test org.modelsphere.jack.graphic.ZoomMotionTest
if [[ -f "$profile/test.sms" ]]; then
    run_test CanvasBench "$profile/test.sms" "$out/diagram.png"
    printf 'Premain-Class: MacSmoke\n' > "$out/test.mf"
    "$jdk/bin/jar" cfm "$out/smoke.jar" "$out/test.mf" -C "$out/classes" .
    opts="-Dmodelsphere.smoke=true -Dmodelsphere.smoke.capture=true -Dapple.awt.UIElement=true"
    opts="$opts '-Duser.home=$profile' '-Dmodelsphere.testLibrary=$out/HiddenWindow.dylib'"
    JAVA_TOOL_OPTIONS="$opts '-javaagent:$out/smoke.jar=$profile/test.sms'" "$app/Contents/MacOS/ModelSphere" "$profile/test.sms"
fi
printf 'Results in %s\n' "$out"
