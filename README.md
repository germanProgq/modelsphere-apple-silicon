# ModelSphere for macOS

Open and edit Open ModelSphere projects on Apple Silicon Macs. Design relational databases, trace data flows and build UML diagrams in the original Swing editor, with Retina rendering, trackpad zoom and familiar Mac shortcuts.

**[Download the latest release](https://github.com/germanProgq/modelsphere-apple-silicon/releases/latest)** · Apple Silicon · macOS 13 or later · Java included

## Install

Download the **DMG**, open it and drag **ModelSphere** into **Applications**. The ZIP contains the same app. It can coexist with Open ModelSphere.app.

The app and disk image have no developer signature or Apple notarization. macOS may block the first launch. See [Apple’s guide to opening downloaded apps](https://support.apple.com/en-us/102445). The build keeps the [automatic Apple Silicon linker signatures](https://developer.apple.com/forums/thread/791270) and the Java vendor’s existing signatures.

## Using the app

Open ModelSphere.app from Applications or select it in Finder under Open With for a trusted `.sms` file. The bundle registers as an alternate editor. A project with one diagram opens directly on that diagram. Larger projects retain the usual Explorer workflow.

The window uses the available display area. Explorer shares width changes with the canvas. Each diagram fits its viewport until you zoom manually. Press **⌘0** to restore automatic fitting.

| Input | Action |
| --- | --- |
| Pinch, ⌘ scroll or Control scroll | Zoom around the pointer |
| Shift scroll | Scroll horizontally |
| ⌘+ and ⌘− | Zoom in and out |
| ⌘N, ⌘O, ⌘S, ⇧⌘S | New, open, save and save as |
| ⌘Z and ⇧⌘Z | Undo and redo |

During a zoom gesture, the canvas can reuse the visible part of a rendered page. Dragging keeps the same grab point on a shape or connector bend. Zoom pauses while you drag. Press **Escape** to cancel. A fresh render at the display scale replaces the preview when the gesture ends. The window and diagram preferences use `~/Library/Application Support/ModelSphere`.

Use trusted models only. The legacy project reader uses Java object deserialization.

## Build

Use an Apple Silicon Mac running macOS 13 or later with the Xcode command line tools, JDK 25, Git and Python 3.

```sh
git clone --recurse-submodules https://github.com/germanProgq/modelsphere-apple-silicon.git modelsphere
cd modelsphere
bash build.sh
```

The result is `dist/ModelSphere.app`. The build runs no signing or notarization step. To build without Git, extract the release’s `-source.tar.gz` archive, which includes the pinned upstream submodule, and run `bash build.sh` from its root.

The build can reuse the arm64 Java 8 runtime from `/Applications/Open ModelSphere.app`. Set `MODELSPHERE_JRE` to an alternate Java 8 JRE directory to select it explicitly. If no local runtime is available, the build downloads the pinned Azul Zulu archive and verifies its SHA-256 digest. The resulting app includes its runtime.

The optional ANSI forward plug-in and MySQL Connector/J 5.1.40 are included only when matching local files are available in the original application, an installed copy or a previous local build. The build reports the status of each component.

## Package a release

Run `bash release.sh` in a clean Git checkout with the submodule initialized. Supply an absolute path to a trusted single-diagram business process project as an optional argument to run the editor tests on a private copy. The script verifies the pinned Java archive, builds the app, checks both packages and writes the DMG, ZIP, complete project source archive and `SHA256SUMS` to `dist/v<version>/`. An existing release directory is left untouched.

## Verify

```sh
bash test.sh
bash test.sh /absolute/path/to/trusted-single-process-diagram.sms
```

The first command checks the arm64 binaries, sample projects, screen placement, zoom math and drawing surfaces. The second adds a rendering benchmark and an end-to-end test of the compiled app. Use a trusted project containing one populated business process diagram. The test creates a local copy, uses a separate profile, keeps the window invisible and checks the controls, resize behavior, manual zoom, fit shortcut, box and connector drags, keyboard moves, undo, redo, saving and reopening. The drag tests compare partial repaints against clean preview frames and use several zoom levels. Use a project with a reachable connector bend for the bend tests. Set `APP` to the absolute path of an installed bundle to test it directly.

The benchmark measures full redraws and cached zoom frames independently on a display-backed surface. It reports the first frame separately, then measures 32 frames after eight warmup frames. Results describe rendering time and exclude physical input and display latency. Test copies and captures stay in ignored directories under `build/`.

## Sources

The [upstream submodule](https://github.com/dvexamples2/OpenModelSphereMirror/tree/972c538122ebb488c358374f57742eb4afdf437b) pins the Open ModelSphere distribution and its sources. `tools/prepare.py` verifies the archive and adapts the original Java classes in a temporary build directory. `editor/` contains the platform integration and rendering code. `native/` contains the launcher, display bridge, bundle metadata and icon generator.

Open ModelSphere is copyright Grandite. The macOS changes dated 2026-12-25 include display scaling, window layout, gesture rendering, file handling, profile isolation and compatibility with diagrams configured to suppress copy suffixes. The port is distributed under the GNU General Public License version 3 or later. See [LICENSE](LICENSE). Bundled third-party components retain their own licenses.
