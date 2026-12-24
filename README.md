# ModelSphere for macOS

An Apple Silicon build of Open ModelSphere 3.2, build 971. A native arm64 launcher embeds the Java runtime. The original Swing editor supplies the project format, menus, tools, Explorer and modeling actions.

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

During a zoom gesture, the canvas can reuse a rendered page. A fresh render at the display scale replaces the preview when the gesture ends. The window and diagram preferences use `~/Library/Application Support/ModelSphere`.

Use trusted models only. The legacy project reader uses Java object deserialization.

## Build

Use an Apple Silicon Mac running macOS 13 or later with the Xcode command line tools, JDK 25, Git and Python 3.

```sh
git clone --recurse-submodules https://github.com/germanProgq/modelsphere.git
cd modelsphere
bash build.sh
```

The result is `dist/ModelSphere.app`. Copy it to Applications. This build is ad hoc signed for local use and has no Apple notarization.

The build can reuse the arm64 Java 8 runtime from `/Applications/Open ModelSphere.app`. Set `MODELSPHERE_JRE` to an alternate Java 8 JRE directory to select it explicitly. If no local runtime is available, the build downloads the pinned Azul Zulu archive and verifies its SHA-256 digest. The resulting app includes its runtime.

The optional ANSI forward plug-in and MySQL Connector/J 5.1.40 are included only when matching local files are available in the original application. The build reports the status of each component.

## Verify

```sh
bash test.sh
bash test.sh /absolute/path/to/trusted-single-process-diagram.sms
```

The first command verifies the signature and checks screen placement, zoom math and drawing surfaces. The second adds a rendering benchmark and an end-to-end test of the compiled app. Use a trusted project containing one populated business process diagram. The test creates a local copy, uses a separate profile, keeps the window invisible and checks the controls, resize behavior, manual zoom, fit shortcut, editing, saving and reopening. Set `APP` to the absolute path of an installed bundle to test it directly.

The benchmark measures full redraws and cached zoom frames independently on a display-backed surface. It reports the first frame separately, then measures 32 frames after eight warmup frames. Results describe rendering time and exclude physical input and display latency. Test copies and captures stay in ignored directories under `build/`.

## Sources

The [upstream submodule](https://github.com/dvexamples2/OpenModelSphereMirror/tree/972c538122ebb488c358374f57742eb4afdf437b) pins the Open ModelSphere distribution and its sources. `tools/prepare.py` verifies the archive and adapts the original Java classes in a temporary build directory. `editor/` contains the platform integration and rendering code. `native/` contains the launcher, display bridge, bundle metadata and icon generator.

Open ModelSphere is copyright Grandite. The macOS changes dated 2026-12-25 include display scaling, window layout, gesture rendering, file handling, profile isolation and compatibility with diagrams configured to suppress copy suffixes. The port is distributed under the GNU General Public License version 3 or later. See [LICENSE](LICENSE). Bundled third-party components retain their own licenses.
