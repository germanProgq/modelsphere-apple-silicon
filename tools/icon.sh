set -euo pipefail
mkdir -p "$1/ModelSphere.iconset"
swiftc -module-cache-path "$PWD/build/modules" native/Icon.swift -o "$1/icon"
"$1/icon" "$1/ModelSphere.iconset"
iconutil -c icns "$1/ModelSphere.iconset" -o "$2"
