import os
import plistlib
import shutil
import subprocess
import sys
import tempfile
import unicodedata
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def compare_project_files(resources):
    with ZipFile("upstream/Open_ModelSphere_3_2_971.zip") as package:
        examples = {
            name.partition("/")[2]: package.read(name)
            for name in package.namelist() if "/examples/" in name and name.lower().endswith(".sms")
        }
    engine = resources / "ModelSphere"
    projects = {path.relative_to(engine).as_posix(): path.read_bytes()
                for path in engine.rglob("*") if path.suffix.lower() == ".sms"}
    check(examples and examples == projects, "Unexpected project data or missing sample projects")


def verify(app):
    contents = app / "Contents"
    check(not (contents / "_CodeSignature").exists(), "Unexpected app-level signature")
    with (contents / "Info.plist").open("rb") as stream:
        info = plistlib.load(stream)
    check(info["CFBundleExecutable"] == "ModelSphere", "Unexpected launcher")
    for name in ("MacOS/ModelSphere", "Frameworks/libModelSphereDisplay.dylib"):
        binary = contents / name
        output = subprocess.check_output(["codesign", "-dvv", binary], stderr=subprocess.STDOUT)
        check(b"linker-signed" in output, f"Expected only the linker signature on {name}")
        with tempfile.TemporaryDirectory() as temp:
            standalone = shutil.copy(binary, temp)
            subprocess.run(["codesign", "--verify", "--strict", standalone], check=True)
    resources = contents / "Resources"
    for name in ("MacOS/ModelSphere", "Frameworks/libModelSphereDisplay.dylib",
                 "Resources/runtime/bin/java", "Resources/runtime/lib/jli/libjli.dylib"):
        subprocess.run(["lipo", "-verify_arch", "arm64", contents / name], check=True)
    for binary in (contents / "MacOS/ModelSphere", resources / "runtime/bin/java"):
        check(os.access(binary, os.X_OK), f"Missing executable permission for {binary.name}")
    compare_project_files(resources)
    for path in app.rglob("*"):
        check(path.name not in {".DS_Store", ".smoke-profile", "ui.png", "diagram.png", "test.sms"}
              and not path.name.startswith("._") and path.suffix.lower() not in {".bak", ".log"},
              f"Unexpected file {path}")
        if path.is_symlink():
            check(not os.path.isabs(os.readlink(path)) and app.resolve() in path.resolve(strict=True).parents,
                  f"External symlink {path}")
        if path.suffix.lower() == ".sms":
            check(resources / "ModelSphere/examples" in path.parents, f"Unexpected model {path}")


def inventory(app):
    def fingerprint(path):
        if path.is_symlink():
            return ("link", os.readlink(path))
        if path.is_dir():
            return ("dir",)
        return ("file", path.stat().st_mode & 0o111, sha256(path.read_bytes()).digest())
    return {unicodedata.normalize("NFC", str(path.relative_to(app))): fingerprint(path)
            for path in app.rglob("*")}


if __name__ == "__main__":
    bundle = Path(sys.argv[1])
    verify(bundle)
    if len(sys.argv) > 2:
        check(inventory(bundle) == inventory(Path(sys.argv[2])), "Packaged app differs from build")
    print(f"PASS {bundle.name} arm64, linker signatures, sample models and package contents")
