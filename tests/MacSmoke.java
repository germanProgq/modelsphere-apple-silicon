import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.KeyStroke;
import javax.swing.JMenuBar;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.Timer;
import org.modelsphere.jack.baseDb.db.Db;
import org.modelsphere.jack.baseDb.db.DbProject;
import org.modelsphere.jack.graphic.DiagramView;
import org.modelsphere.jack.graphic.ViewportMath;
import org.modelsphere.jack.srtool.ApplicationContext;
import org.modelsphere.jack.srtool.DefaultMainFrame;
import org.modelsphere.jack.srtool.graphic.DiagramInternalFrame;

public final class MacSmoke {
    private static final int POLL_MS = 40;
    private static final int SETTLE_MS = 350;
    private static final int TIMEOUT_SECONDS = 90;
    private static final LinkOption NO_LINKS = LinkOption.NOFOLLOW_LINKS;
    private static final Path PROFILE = Paths.get(System.getProperty("user.home"));
    private static final long START = System.nanoTime();
    private static volatile String phase = "launch";

    private interface Probe {
        boolean ready() throws Exception;
    }

    public static void premain(String file) {
        try {
            require(Boolean.getBoolean("modelsphere.smoke"), "Hidden smoke mode required");
            Path fixture = checkFixture(Paths.get(file));
            Executors.newSingleThreadScheduledExecutor().schedule(() -> {
                System.err.println("FAIL timeout during " + phase);
                Runtime.getRuntime().halt(2);
            }, TIMEOUT_SECONDS, TimeUnit.SECONDS);
            HiddenWindow.enable();
            java.util.function.Consumer<DefaultMainFrame> mask = ModelSphereMac.beforeShow;
            ModelSphereMac.beforeShow = frame -> {
                mask.accept(frame);
                EventQueue.invokeLater(() -> await("open", () -> opened(fixture)));
            };
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private static Path checkFixture(Path path) throws IOException {
        Path home = PROFILE.toRealPath();
        require(Files.isRegularFile(home.resolve(".smoke-profile"), NO_LINKS),
            "Refusing to use an unmarked profile");
        require(path.isAbsolute() && Paths.get("test.sms").equals(path.getFileName())
            && Files.isRegularFile(path, NO_LINKS) && Files.isReadable(path) && Files.isWritable(path)
            && home.resolve("test.sms").equals(path.toRealPath()), "Expected a writable test copy in user.home");
        require(((Number) Files.getAttribute(path, "unix:nlink", NO_LINKS)).intValue() == 1,
            "Refusing to save a hard link");
        require(Files.notExists(home.resolve("test.sms.bak"), NO_LINKS), "Expected a fresh fixture");
        return path.toRealPath();
    }

    private static void await(String name, Probe probe) {
        phase = name;
        new Timer(POLL_MS, event -> {
            try {
                if (probe.ready()) ((Timer) event.getSource()).stop();
            } catch (Throwable failure) {
                fail(failure);
            }
        }).start();
    }

    private static boolean opened(Path fixture) throws Exception {
        DefaultMainFrame frame = ApplicationContext.getDefaultMainFrame();
        if (frame == null || !frame.isShowing()) return false;
        JInternalFrame[] windows = frame.getDiagramInternalFrames();
        if (windows.length == 0) return false;
        require(windows.length == 1 && Db.getDbs().length == 1, "Expected one diagram and one project");
        DiagramInternalFrame diagram = (DiagramInternalFrame) windows[0];
        DiagramView view = diagram.getDiagram().getMainView();
        if (!diagram.isMaximum() || !view.isShowing() || !fitted(view)) return false;
        require(view.getModel().getContentRect() != null, "Empty diagram");
        checkControls(frame);
        report("open", START, view);
        if (Boolean.getBoolean("modelsphere.smoke.capture")) capture(frame, fixture.resolveSibling("ui.png"));
        Dimension original = frame.getSize();
        Dimension viewport = extent(view);
        long resizeStart = System.nanoTime();
        frame.setSize(Math.min(1050, original.width * 3 / 4), Math.min(700, original.height * 3 / 4));
        await("resize", () -> {
            if (extent(view).equals(viewport) || !fitted(view)) return false;
            report("resize", resizeStart, view);
            if (frame.getWidth() >= 800) {
                require(extent(view).width >= frame.getWidth() * .60,
                    "Explorer consumed too much of the smaller window");
            }
            zoom(frame, view, original, diagram.getDiagram().getProject(), fixture);
            return true;
        });
        return true;
    }

    private static void checkControls(DefaultMainFrame frame) {
        JMenuBar menu = frame.getJMenuBar();
        JToolBar toolbar = frame.getInstallToolBar(DefaultMainFrame.FILE_TOOLBAR);
        JTree explorer = frame.getExplorerPanel().getMainView();
        require(menu != null && menu.getMenuCount() >= 2 && menu.getMenu(0).getItemCount() > 0,
            "File menu unavailable");
        require(toolbar != null && toolbar.isShowing() && toolbar.getComponentCount() > 0,
            "File toolbar unavailable");
        require(explorer.isShowing() && explorer.getRowCount() > 0, "Explorer unavailable or empty");
        System.out.printf("menus=%d fileTools=%d explorerRows=%d%n",
            menu.getMenuCount(), toolbar.getComponentCount(), explorer.getRowCount());
    }

    private static Dimension extent(DiagramView view) {
        return ((JViewport) view.getParent()).getExtentSize();
    }

    private static boolean fitted(DiagramView view) {
        Dimension pane = extent(view);
        Rectangle page = view.getModel().getDrawingArea();
        if (page == null || page.isEmpty() || pane.width <= 2 || pane.height <= 2) return false;
        float scale = view.getZoomFactor();
        phase = "fit page=" + page.getSize() + " viewport=" + pane + " zoom=" + scale;
        return scale == (float) ViewportMath.fit(page, pane);
    }

    private static void zoom(DefaultMainFrame frame, DiagramView view, Dimension original,
                             DbProject project, Path fixture) {
        float before = view.getZoomFactor();
        Rectangle visible = view.getVisibleRect();
        MouseWheelEvent wheel = new MouseWheelEvent(view, MouseWheelEvent.MOUSE_WHEEL,
            System.currentTimeMillis(), InputEvent.CTRL_DOWN_MASK, (int) visible.getCenterX(),
            (int) visible.getCenterY(), 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -1);
        long start = System.nanoTime();
        view.dispatchEvent(wheel);
        require(wheel.isConsumed(), "Ctrl-wheel ignored");
        await("Ctrl-wheel", () -> {
            float manual = view.getZoomFactor();
            if (manual <= before) return false;
            require(Float.isFinite(manual), "Invalid zoom");
            report("Ctrl-wheel", start, view);
            Dimension smaller = extent(view);
            frame.setSize(original);
            long resized = System.nanoTime();
            await("preserve zoom", () -> {
                require(view.getZoomFactor() == manual, "Resize discarded manual zoom");
                if (extent(view).width <= smaller.width || elapsed(resized) < SETTLE_MS) return false;
                report("manual zoom preserved", resized, view);
                refit(frame, view, project, fixture);
                return true;
            });
            return true;
        });
    }

    private static void refit(DefaultMainFrame frame, DiagramView view, DbProject project, Path fixture) {
        JComponent root = frame.getRootPane();
        KeyStroke key = KeyStroke.getKeyStroke(KeyEvent.VK_0, InputEvent.META_DOWN_MASK);
        Object binding = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(key);
        require(binding != null, "Missing Command-0 binding");
        Action action = root.getActionMap().get(binding);
        require(action != null && action.isEnabled(), "Fit action unavailable");
        long start = System.nanoTime();
        action.actionPerformed(new ActionEvent(root, ActionEvent.ACTION_PERFORMED, "refit"));
        await("Command-0", () -> {
            if (!fitted(view)) return false;
            report("Command-0", start, view);
            phase = "drag";
            DragSmoke.run(view,project.getDb());
            saveAndClose(frame, project, fixture);
            return true;
        });
    }

    private static void saveAndClose(DefaultMainFrame frame, DbProject project, Path fixture) throws Exception {
        phase = "save";
        require(checkFixture(Paths.get(project.getRamFileName())).equals(fixture), "Unexpected save target");
        String edit = "ModelSphere smoke " + START;
        Db db = project.getDb();
        db.beginWriteTrans("Edit disposable project description");
        try {
            project.setDescription(edit);
            db.commitTrans();
        } catch (Exception failure) {
            db.abortTrans();
            throw failure;
        }
        require(project.getLastSaveTrans() != db.getTransCount(), "Edit was not recorded");
        long start = System.nanoTime();
        require(frame.saveCurrentProject(project, false), "Save failed");
        require(Files.size(fixture) > 0 && project.getLastSaveTrans() == db.getTransCount(),
            "Project still modified after save");
        System.out.printf("save=%dms%n", elapsed(start));
        frame.closeProject(project);
        await("close after save", () -> {
            if (!closed(frame)) return false;
            reopen(frame, fixture, edit);
            return true;
        });
    }

    private static void reopen(DefaultMainFrame frame, Path fixture, String edit) throws Exception {
        phase = "reopen";
        long start = System.nanoTime();
        DbProject restored = frame.doOpenFromFile(fixture.toString());
        require(restored != null, "Could not reopen the saved project");
        Db db = restored.getDb();
        db.beginReadTrans();
        try {
            require(edit.equals(restored.getDescription()), "Saved edit was lost");
        } finally {
            db.commitTrans();
        }
        require(restored.getLastSaveTrans() == db.getTransCount(), "Reopened project marked modified");
        System.out.printf("reopen=%dms%n", elapsed(start));
        frame.closeProject(restored);
        await("close after reopen", () -> {
            if (!closed(frame)) return false;
            frame.dispose();
            System.out.printf("PASS MacSmoke open, fit, resize, Ctrl-wheel, Command-0, save, reopen, close (%dms)%n",
                elapsed(START));
            System.exit(0);
            return true;
        });
    }

    private static boolean closed(DefaultMainFrame frame) {
        return Db.getDbs().length == 0 && frame.getDiagramInternalFrames().length == 0;
    }

    private static void capture(DefaultMainFrame frame, Path file) throws IOException {
        BufferedImage image = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            frame.printAll(graphics);
        } finally {
            graphics.dispose();
        }
        try (OutputStream output = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW)) {
            require(ImageIO.write(image, "png", output), "PNG encoder unavailable");
        }
    }

    private static long elapsed(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    private static void report(String action, long start, DiagramView view) {
        Dimension pane = extent(view);
        System.out.printf("%s=%dms viewport=%dx%d zoom=%.5f%n",
            action, elapsed(start), pane.width, pane.height, view.getZoomFactor());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void fail(Throwable failure) {
        System.err.println("FAIL MacSmoke during " + phase);
        failure.printStackTrace();
        System.exit(1);
    }
}
