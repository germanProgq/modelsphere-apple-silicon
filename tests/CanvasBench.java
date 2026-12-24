import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.JScrollPane;
import org.modelsphere.jack.baseDb.db.Db;
import org.modelsphere.jack.baseDb.db.DbEnumeration;
import org.modelsphere.jack.baseDb.db.DbRAM;
import org.modelsphere.jack.baseDb.db.DbSemanticalObject;
import org.modelsphere.jack.graphic.DiagramView;
import org.modelsphere.jack.graphic.GraphicComponent;
import org.modelsphere.jack.graphic.GestureProbe;
import org.modelsphere.jack.graphic.tool.Tool;
import org.modelsphere.jack.graphic.tool.ToolButtonGroup;
import org.modelsphere.jack.srtool.ApplicationContext;
import org.modelsphere.jack.srtool.FocusManager;
import org.modelsphere.jack.srtool.graphic.ApplicationDiagram;
import org.modelsphere.sms.SMSVersionConverter;
import org.modelsphere.sms.be.BEGraphicComponentFactory;
import org.modelsphere.sms.be.db.DbBEDiagram;
import org.modelsphere.sms.db.DbSMSGraphicalObject;
import org.modelsphere.sms.db.DbSMSProject;

public final class CanvasBench {
    private static final long SMS_MAGIC = 81500477737620267L;
    private static final int WIDTH = 1140;
    private static final int HEIGHT = 800;
    private static final int SCALE = 2;
    private static final int WARMUP = 8;
    private static final int SAMPLES = 32;

    public static void main(String[] args) {
        try {
            if (args.length < 1 || args.length > 2)
                throw new IllegalArgumentException("Usage: CanvasBench /absolute/trusted.sms [preview.png]");
            Path input = Paths.get(args[0]);
            if (!input.isAbsolute() || !Files.isRegularFile(input))
                throw new IllegalArgumentException("Expected an absolute path to a trusted SMS file");
            Path preview = args.length == 2 ? Paths.get(args[1]) : null;
            if (preview != null && Files.exists(preview) && Files.isSameFile(input, preview))
                throw new IllegalArgumentException("Preview must be separate from the source model");
            MacDisplay.install();
            FutureTask<BufferedImage> task = new FutureTask<>(() -> run(input));
            EventQueue.invokeAndWait(task);
            BufferedImage result = task.get();
            if (preview != null && !ImageIO.write(result, "png", preview.toFile()))
                throw new IOException("No PNG encoder available");
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static DbSMSProject load(Db db, Path input) throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(input)))) {
            if (in.readLong() != SMS_MAGIC) throw new IOException("Invalid SMS header");
            SMSVersionConverter converter = new SMSVersionConverter();
            converter.setOldVersion(in.readInt() & 0xffff);
            converter.setOldDistributorID(in.readInt());
            converter.setOldReleaseStatus(in.readInt());
            return (DbSMSProject) db.getRoot().load(in, converter);
        }
    }

    private static DbBEDiagram firstDiagram(DbSMSProject project) throws Exception {
        DbEnumeration diagrams = project.componentTree(DbBEDiagram.metaClass);
        try {
            if (!diagrams.hasMoreElements()) throw new AssertionError("No process diagram found");
            return (DbBEDiagram) diagrams.nextElement();
        } finally {
            diagrams.close();
        }
    }

    private static ApplicationDiagram createDiagram(Db db, DbBEDiagram model) throws Exception {
        ApplicationContext.setFocusManager(FocusManager.getSingleton());
        ToolButtonGroup tools = new ToolButtonGroup();
        tools.addTool(new Tool(0, "Select", new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)), true);
        Method mode = Db.class.getDeclaredMethod("setTransMode", int.class);
        mode.setAccessible(true);
        int initial = db.getTransMode();
        mode.invoke(db, Db.TRANS_REFRESH);
        try {
            return new ApplicationDiagram((DbSemanticalObject) model.getComposite(), model,
                    new BEGraphicComponentFactory(), tools);
        } finally {
            mode.invoke(db, initial);
        }
    }

    private static void layout(ApplicationDiagram diagram, DbBEDiagram model) throws Exception {
        diagram.beginComputePos();
        DbEnumeration parts = model.getComponents().elements();
        try {
            while (parts.hasMoreElements()) {
                Object peer = ((DbSMSGraphicalObject) parts.nextElement()).getGraphicPeer();
                if (peer instanceof GraphicComponent) diagram.setComputePos((GraphicComponent) peer);
            }
        } finally {
            parts.close();
        }
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        try {
            diagram.endComputePos(g);
        } finally {
            g.dispose();
        }
        Rectangle content = diagram.getContentRect();
        if (content == null || content.isEmpty()) throw new AssertionError("No diagram graphics");
        DiagramView view = diagram.getMainView();
        JScrollPane pane = new JScrollPane(view);
        pane.setSize(WIDTH, HEIGHT);
        pane.doLayout();
        view.setSize(view.getPreferredSize());
    }

    private static BufferedImage run(Path input) throws Exception {
        if (!EventQueue.isDispatchThread()) throw new AssertionError("Expected the EDT");
        Init.run();
        Db db = new DbRAM();
        DbSMSProject project = load(db, input);
        db.beginReadTrans();
        try {
            DbBEDiagram model = firstDiagram(project);
            ApplicationDiagram diagram = createDiagram(db, model);
            layout(diagram, model);
            DiagramView view = diagram.getMainView();
            measure(view,false);
            measure(view,true);
            BufferedImage preview = preview(view);
            db.commitTrans();
            return preview;
        } catch (Exception | Error failure) {
            db.abortTrans();
            throw failure;
        }
    }

    private static void paint(DiagramView view, Graphics2D g, int expected) {
        try {
            AffineTransform backing = ((sun.java2d.SunGraphics2D) g).transform;
            if (backing.getScaleX() != expected || backing.getScaleY() != expected)
                throw new AssertionError("Unexpected backing scale " + backing);
            g.setClip(0, 0, Math.min(WIDTH, view.getWidth()), Math.min(HEIGHT, view.getHeight()));
            if (g.getClipBounds().isEmpty()) throw new AssertionError("Empty paint clip");
            view.paintComponent(g);
        } finally {
            g.dispose();
        }
    }

    private static void measure(DiagramView view,boolean gesture) {
        GraphicsConfiguration display = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        VolatileImage screen = display.createCompatibleVolatileImage(WIDTH, HEIGHT);
        int density = ((sun.awt.CGraphicsDevice)display.getDevice()).getScaleFactor();
        double[] times = new double[SAMPLES];
        try {
            for (int i = 0; i < WARMUP + SAMPLES; i++) {
                if (screen.validate(display) == VolatileImage.IMAGE_INCOMPATIBLE)
                    throw new AssertionError("Incompatible display surface");
                long start = System.nanoTime();
                float factor = 0.76f - (i % 8) * 0.025f;
                if (gesture) GestureProbe.zoom(view,factor);
                else view.setZoomFactor(factor);
                paint(view,screen.createGraphics(),density);
                Toolkit.getDefaultToolkit().sync();
                long elapsed = System.nanoTime() - start;
                if (screen.contentsLost()) throw new AssertionError("Lost display surface");
                if (i == 0) System.out.printf("First frame %.2f ms%n",elapsed/1_000_000.0);
                if (i >= WARMUP) times[i - WARMUP] = elapsed / 1_000_000.0;
            }
            requireContent(screen.getSnapshot());
        } finally {
            GestureProbe.stop(view);
            screen.flush();
        }
        Arrays.sort(times);
        double median = (times[SAMPLES / 2 - 1] + times[SAMPLES / 2]) / 2;
        double p95 = times[(int) Math.ceil(SAMPLES * 0.95) - 1];
        System.out.printf(Locale.ROOT, "%s %dx (%d frames) median %.2f ms, p95 %.2f ms%n",
                gesture ? "Gesture" : "Full redraw",density,SAMPLES,median,p95);
    }

    private static BufferedImage preview(DiagramView view) {
        view.setZoomFactor(view.getPanoramaZoomFactor());
        int width = Math.min(WIDTH, view.getWidth()) * SCALE;
        int height = Math.min(HEIGHT, view.getHeight()) * SCALE;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.scale(SCALE, SCALE);
        paint(view,g,SCALE);
        requireContent(image);
        return image;
    }

    private static void requireContent(BufferedImage image) {
        int background = image.getRGB(0, 0);
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                if (image.getRGB(x, y) != background) return;
        throw new AssertionError("Blank 2x rendering");
    }
}
