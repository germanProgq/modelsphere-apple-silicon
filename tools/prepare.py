from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile
import shutil
import sys
import drag

base = Path("upstream")
archive = base / "Open_ModelSphere_3_2_971.zip"
sources = Path(sys.argv[1])
resources = Path(sys.argv[2])
engine = resources / "ModelSphere"
expected = "39929bdc415b13056aadac7fbbf710a69fb9eb02e4c27f365af60aee3ee33e03"
if sha256(archive.read_bytes()).hexdigest() != expected:
    raise ValueError("Unexpected Open ModelSphere distribution")
with ZipFile(archive) as package:
    package.extractall(resources)
(resources / "Open_ModelSphere_971").rename(engine)
(resources / "Open_ModelSphere_971\\DÉMARREZ.TXT").rename(engine / "DÉMARREZ.TXT")
shutil.copyfile(engine / "locale_en.properties", engine / "locale.properties")


def adapt(name, changes):
    module = name.split("/")[0]
    source = base / "workspace" / ("org.modelsphere." + module) / "src/org/modelsphere" / name
    result = source.read_text(encoding="latin-1")
    for old, new in changes:
        if isinstance(old, tuple):
            start, stop = old
            if result.count(start) != 1 or result.count(stop) != 1:
                raise ValueError(f"Ambiguous source boundaries in {name} at {start}")
            old = result[result.index(start):result.index(stop, result.index(start))]
        if result.count(old) != 1:
            raise ValueError(f"Source mismatch in {name} at {old}")
        result = result.replace(old, new)
    (sources / source.name).write_text(result, encoding="UTF-8")


drag.install(adapt)
adapt("jack/graphic/DiagramView.java", [
    ("private int xPressed, yPressed;", "private int xPressed, yPressed, screenXPressed, screenYPressed;"),
    ("public final void mousePressed(MouseEvent e) {", """public final void mousePressed(MouseEvent e) {
        screenXPressed = e.getXOnScreen();
        screenYPressed = e.getYOnScreen();
        MacViewport.beforePress(this,e);
        GestureLayer.invalidate(this);"""),
    ("public final void mouseReleased(MouseEvent e) {", """public final void mouseReleased(MouseEvent e) {
        if (!inDrag && SwingUtilities.isLeftMouseButton(e) && currentTool == toolPressed
                && currentTool instanceof org.modelsphere.jack.graphic.tool.SelectTool
                && (Math.abs(e.getXOnScreen()-screenXPressed) >= DRAG_TRESHOLD
                    || Math.abs(e.getYOnScreen()-screenYPressed) >= DRAG_TRESHOLD))
            mouseDragged(e);
        MacViewport.afterRelease(this,e);
        MouseEvent release = unzoom(e);"""),
    ("currentTool.mouseReleased(unzoom(e));", "currentTool.mouseReleased(release);"),
    ("return new MouseEvent(this, e.getID(), e.getWhen(), e.getModifiers(),",
     """if (inDrag && currentTool instanceof org.modelsphere.jack.graphic.tool.SelectTool
                && (e.getID() == MouseEvent.MOUSE_RELEASED || e.getID() == MouseEvent.MOUSE_DRAGGED))
            return DragPreview.pointer(this,e,xPressed,yPressed);
        return new MouseEvent(this, e.getID(), e.getWhen(), e.getModifiers(),"""),
    ("addMouseWheelListener(listener);", "MacViewport.install(this, listener);"),
    ("model.paint(g, this, drawingMode, 0,", "GestureLayer.paint(model, g, this, drawingMode, 0,"),
    ("public final void setZoomFactor(float newZoomFactor) {",
     "public final void setZoomFactor(float newZoomFactor) { if (MacViewport.locked(this)) return;"),
    ("if (enlarge) {", "if (enlarge && !MacViewport.changing(this)) {"),
    ("zoomFactor = newZoomFactor;", "zoomFactor = newZoomFactor; MacViewport.changed(this);"),
    ("model.removeDiagramListener(this);", "MacViewport.dispose(this); model.removeDiagramListener(this);"),
    ("public final void areaDamaged(Rectangle rect) {", "public final void areaDamaged(Rectangle rect) { GestureLayer.invalidate(this);"),
    ("public final void drawingAreaResized() {", "public final void drawingAreaResized() { GestureLayer.invalidate(this);")
])
adapt("jack/awt/tree/CheckRenderer.java", [
    ('UIManager.getIcon("CheckBox.icon").getIconWidth()', '(UIManager.getIcon("CheckBox.icon") == null ? 16 : UIManager.getIcon("CheckBox.icon").getIconWidth())')
])
adapt("sms/Application.java", [
    ("public class Application {", "public class Application { public static java.util.function.Consumer<DefaultMainFrame> prepareWindow = window -> {};"),
    ("frame.setVisible(true);", "prepareWindow.accept(frame); frame.setVisible(true);")
])
adapt("jack/srtool/DefaultMainFrame.java", [
    ("new ObjectInputStream(new FileInputStream(fileName))", "new ObjectInputStream(new java.io.BufferedInputStream(new FileInputStream(fileName), 65536))"),
    ("new ObjectOutputStream(new FileOutputStream(fileName))", "new ObjectOutputStream(new java.io.BufferedOutputStream(new FileOutputStream(fileName), 65536))")
])
for box in ("BEActorBox", "BEStoreBox", "BEUseCaseBox"):
    adapt(f"sms/be/graphic/{box}.java", [
        ("return MessageFormat.format(pattern,\n                new Object[] { new Integer(index), new Integer(count) });",
         "return DiagramLabels.copySuffix(MessageFormat.format(pattern, new Object[]{index,count}), dboG);")
    ])
adapt("jack/graphic/tool/ZoomCombo.java", [
    ("""                DiagramView diagView = (focusObject instanceof ApplicationDiagram ? ((ApplicationDiagram) focusObject)
                        .getMainView()
                        : null);
                setDiagramView(diagView);""", "                update();")
])
for position in ("Bottom", "Left", "Right"):
    adapt(f"jack/srtool/Left{position}MFLayoutManager.java", [
        ("mainSplitPane.setMinimumSize(new Dimension(30, 30));",
         "mainSplitPane.setMinimumSize(new Dimension(30, 30)); mainSplitPane.setResizeWeight(0.30);")
    ])
for name in ("jack/srtool/ApplicationContext.java", "jack/plugins/PluginsConfiguration.java", "jack/srtool/actions/LogAction.java"):
    adapt(name, [
        ('System.getProperty("user.home")', 'System.getProperty("modelsphere.profile", System.getProperty("user.home"))')
    ])

local = [app / "Contents/Resources/ModelSphere" for app in (
    Path("/Applications/Open ModelSphere.app"), Path("/Applications/ModelSphere.app"), Path("dist/ModelSphere.app")
)]
components = {
    "plugins/org.modelsphere.plugins.ansi_forward.jar": "c612b2be605e997db563a0d6f6b64e3d3348fe5bc480ef877326780f5593756e",
    "drivers/mysql-connector-java-5.1.40-bin.jar": "83232082a005492a0f01678d08d5426afae716af2d47e799e06444e1a9db6350",
}
for name, fingerprint in components.items():
    for directory in local:
        path = directory / name
        if path.is_file() and sha256(path.read_bytes()).hexdigest() == fingerprint:
            shutil.copyfile(path, engine / name)
            print(f"Included local component {name}")
            break
    else:
        print(f"Skipped optional component {name} (no matching local copy)", file=sys.stderr)
