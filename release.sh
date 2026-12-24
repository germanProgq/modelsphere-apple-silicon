set -euo pipefail
cd "$(dirname "$0")"
export COPYFILE_DISABLE=1
version="$(plutil -extract CFBundleShortVersionString raw native/Info.plist)"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
name="ModelSphere-$version"
binary="$name-macOS-arm64"
target="$PWD/dist/v$version"
if [[ -e "$target" ]]; then
    printf 'Release directory already exists at %s\n' "$target" >&2
    exit 1
fi
changes="$(git status --porcelain --untracked-files=normal --ignore-submodules=none)"
if [[ -n "$changes" ]]; then
    printf 'Commit the source changes before packaging a release.\n' >&2
    exit 1
fi
commit="$(git rev-parse HEAD)"
upstream="$(git rev-parse HEAD:upstream)"
test "$(git -C upstream rev-parse HEAD)" = "$upstream"
MODELSPHERE_RELEASE=1 bash build.sh
work="$(mktemp -d "$PWD/build/release.XXXXXX")"
assets="$work/assets"
app="$PWD/dist/ModelSphere.app"
stage="$work/image"
mount="$work/mount"
source_dir="$work/$name-source"
mkdir -p "$stage" "$assets" "$mount" "$source_dir/upstream"
ditto --norsrc --noextattr --noacl "$app" "$stage/ModelSphere.app"
ditto -ck --keepParent --norsrc --noextattr --noacl "$stage/ModelSphere.app" "$assets/$binary.zip"
ditto -xk "$assets/$binary.zip" "$work/unpacked"
python3 tests/ReleaseTest.py "$work/unpacked/ModelSphere.app" "$app"
APP="$work/unpacked/ModelSphere.app" bash test.sh "$@"
ln -s /Applications "$stage/Applications"
hdiutil create -quiet -format UDZO -fs HFS+ -volname "ModelSphere $version" -srcfolder "$stage" "$assets/$binary.dmg"
hdiutil verify -quiet "$assets/$binary.dmg"
hdiutil attach -quiet -readonly -nobrowse -noautoopen -mountpoint "$mount" "$assets/$binary.dmg"
trap 'hdiutil detach -quiet "$mount"' EXIT
test "$(readlink "$mount/Applications")" = /Applications
python3 tests/ReleaseTest.py "$mount/ModelSphere.app" "$app"
hdiutil detach -quiet "$mount"
trap - EXIT
git archive "$commit" | tar -xf - -C "$source_dir"
git -C upstream archive "$upstream" | tar -xf - -C "$source_dir/upstream"
tar -czf "$assets/$name-source.tar.gz" -C "$work" "$name-source"
(
    cd "$assets"
    shasum -a 256 "$binary.dmg" "$binary.zip" "$name-source.tar.gz" > SHA256SUMS
    shasum -a 256 -c SHA256SUMS
)
mv "$assets" "$target"
printf 'Verified release %s from %s\n' "$target" "$commit"
