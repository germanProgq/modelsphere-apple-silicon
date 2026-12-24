set -euo pipefail
cd "$(dirname "$0")"
test "$(uname -m)" = arm64
jdk="$(/usr/libexec/java_home -v 25)"
source tools/classpath.sh
mkdir -p build dist
work="$(mktemp -d "$PWD/build/compile.XXXXXX")"
bundle="$work/ModelSphere.app"
contents="$bundle/Contents"
res="$contents/Resources"
mkdir -p "$contents/MacOS" "$contents/Frameworks" "$res" "$work/src" "$work/classes"
cp native/Info.plist "$contents/"
python3 tools/prepare.py "$work/src" "$res"
bash tools/runtime.sh "$res/runtime"
clang -O3 -Wall -Wextra -Werror -mmacosx-version-min=13.0 "-DOMS_CP=\"$cp_editor\"" native/main.c -o "$contents/MacOS/ModelSphere"
lib="$contents/Frameworks/libModelSphereDisplay.dylib"
clang -O3 -Wall -Wextra -Werror -mmacosx-version-min=13.0 -dynamiclib -framework CoreGraphics -I"$jdk/include" -I"$jdk/include/darwin" -install_name @rpath/libModelSphereDisplay.dylib native/MacDisplay.c -o "$lib"
codesign --force --sign - "$lib"
"$jdk/bin/javac" -source 8 -target 8 -XDignore.symbol.file -Xlint:-options -proc:none -encoding UTF-8 -bootclasspath "$res/runtime/lib/rt.jar" -classpath "$res/ModelSphere/modelsphere.jar:$res/ModelSphere/lib/*" -d "$work/classes" editor/*.java "$work"/src/*.java
"$jdk/bin/jar" cf "$res/Launcher.jar" -C "$work/classes" .
bash tools/icon.sh "$work" "$res/ModelSphere.icns"
plutil -lint "$contents/Info.plist"
codesign --force --sign - "$bundle"
codesign --verify --strict --deep "$bundle"
if [[ -e dist/ModelSphere.app ]]; then
    mv dist/ModelSphere.app "$work/Previous.app"
fi
mv "$bundle" dist/
printf 'Built %s/dist/ModelSphere.app\n' "$PWD"
