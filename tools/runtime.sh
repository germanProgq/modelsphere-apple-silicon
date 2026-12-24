set -euo pipefail
installed='/Applications/Open ModelSphere.app/Contents/Resources/runtime'
archive=zulu8.98.0.201-ca-jdk8.0.514-macosx_aarch64.tar.gz
digest=792935f732653f5c4fd4cdc68e3ade65cb1fa1fda6b6769fc5dd8098b330b298
runtime="${MODELSPHERE_JRE:-$installed}"
if [[ "${MODELSPHERE_RELEASE:-0}" = 1 || ! -x "$runtime/bin/java" ]]; then
    mkdir -p .runtime
    if [[ ! -s ".runtime/$archive" ]]; then
        curl -fLSs --retry 3 "https://cdn.azul.com/zulu/bin/$archive" -o ".runtime/$archive.part"
        mv ".runtime/$archive.part" ".runtime/$archive"
    fi
    echo "$digest  .runtime/$archive" | shasum -a 256 -c -
    work="$(mktemp -d "$PWD/build/jre.XXXXXX")"
    root="${archive%.tar.gz}/Contents/Home/jre"
    tar -xzf ".runtime/$archive" -C "$work" "$root"
    runtime="$work/$root"
fi
test -f "$runtime/lib/rt.jar"
test -f "$runtime/lib/jli/libjli.dylib"
lipo -verify_arch arm64 "$runtime/bin/java"
ditto --norsrc --noextattr --noacl "$runtime" "$1"
