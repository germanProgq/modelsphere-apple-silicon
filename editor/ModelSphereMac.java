import com.apple.eawt.FullScreenUtilities;
import java.awt.Frame;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.swing.*;
import org.modelsphere.jack.baseDb.db.*;
import org.modelsphere.jack.graphic.MacViewport;
import org.modelsphere.jack.preference.PropertiesManager;
import org.modelsphere.jack.srtool.ApplicationContext;
import org.modelsphere.jack.srtool.DefaultMainFrame;
import org.modelsphere.jack.srtool.graphic.DiagramInternalFrame;
import org.modelsphere.sms.Application;
import org.modelsphere.sms.actions.ShowLicenseAction;
import org.modelsphere.sms.db.DbSMSDiagram;
import org.modelsphere.sms.features.startupwizard.StartupWizardModel;

public final class ModelSphereMac {
    private static final CompletableFuture<DefaultMainFrame> ready = new CompletableFuture<>();
    static Consumer<DefaultMainFrame> beforeShow = frame -> {};

    public static void main(String[] args) throws Exception {
        Path profile = Paths.get(System.getProperty("user.home"),"Library","Application Support","ModelSphere");
        Files.createDirectories(profile);
        System.setProperty("modelsphere.profile",profile.toString());
        MacDisplay.install();
        com.apple.eawt.Application mac = com.apple.eawt.Application.getApplication();
        mac.setOpenFileHandler(event -> event.getFiles().forEach(ModelSphereMac::enqueue));
        mac.setQuitHandler((event, response) -> {
            response.cancelQuit();
            onReady(frame -> frame.dispatchEvent(new WindowEvent(frame,WindowEvent.WINDOW_CLOSING)));
        });
        mac.addAppEventListener((com.apple.eawt.AppReOpenedListener)event ->
                onReady(frame -> reveal(frame)));
        for (String arg : args) enqueue(new File(arg));
        Application.prepareWindow = ModelSphereMac::prepare;
        DefaultMainFrame.registerInitialiser(ModelSphereMac::finish);
        new Application(new String[]{"-nosplash"});
    }

    private static void prepare(DefaultMainFrame frame) {
        FullScreenUtilities.setWindowCanFullScreen(frame,true);
        ScreenPlacement.install(frame);
        frame.getJDesktopPane().addContainerListener(new ContainerAdapter() {
            @Override public void componentAdded(ContainerEvent event) {
                if (event.getChild() instanceof DiagramInternalFrame) {
                    DiagramInternalFrame window = (DiagramInternalFrame)event.getChild();
                    SwingUtilities.invokeLater(() -> attach(window));
                }
            }
        });
        beforeShow.accept(frame);
    }

    private static void attach(DiagramInternalFrame window) {
        if (window.isClosed() || window.getDesktopPane() == null) return;
        window.validate();
        MacViewport.attach(window.getDiagram().getMainView());
    }

    private static void finish() {
        PropertiesManager.getPreferencePropertiesSet().getPropertyBoolean(ShowLicenseAction.class,
            ShowLicenseAction.SHOW_LICENSE_AT_STARTUP_KEY, false);
        PropertiesManager.APPLICATION_PROPERTIES_SET.getPropertyBoolean(StartupWizardModel.class,
            "ModelCreationWizardEnabled", false);
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            DefaultMainFrame frame = ApplicationContext.getDefaultMainFrame();
            MacKeys.install(frame);
            for (JInternalFrame window : frame.getDiagramInternalFrames()) attach((DiagramInternalFrame)window);
            ready.complete(frame);
        }));
    }

    private static void onReady(Consumer<DefaultMainFrame> task) {
        ready.thenAccept(frame -> SwingUtilities.invokeLater(() -> task.accept(frame)));
    }

    private static void enqueue(File file) {
        onReady(frame -> open(frame,file));
    }

    private static void reveal(DefaultMainFrame frame) {
        if ((frame.getExtendedState() & Frame.ICONIFIED) != 0)
            frame.setExtendedState(frame.getExtendedState() & ~Frame.ICONIFIED);
        frame.toFront();
    }

    private static void open(DefaultMainFrame frame, File file) {
        try {
            if (!file.isFile() || !file.canRead() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".sms"))
                throw new IllegalArgumentException("Please choose a readable .sms project.");
            File source = file.getCanonicalFile();
            DbProject project = findOpen(source);
            if (project == null) project = frame.doOpenFromFile(source.getPath());
            if (project != null) display(frame,project);
            reveal(frame);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame,e.toString(),"ModelSphere",JOptionPane.ERROR_MESSAGE);
        }
    }
    private static DbProject findOpen(File file) throws Exception {
        for (Db db : Db.getDbs()) {
            db.beginReadTrans();
            try {
                DbEnumeration projects = db.getRoot().getComponents().elements(DbProject.metaClass);
                try {
                    while (projects.hasMoreElements()) {
                        DbProject project = (DbProject)projects.nextElement();
                        String path = project.getRamFileName();
                        if (path != null && new File(path).getCanonicalFile().equals(file)) return project;
                    }
                } finally { projects.close(); }
            } finally { db.commitTrans(); }
        }
        return null;
    }

    private static void display(DefaultMainFrame frame, DbProject project) throws Exception {
        Db db = project.getDb();
        db.beginReadTrans();
        try {
            DbEnumeration items = project.componentTree(DbSMSDiagram.metaClass);
            try {
                if (!items.hasMoreElements()) return;
                DbObject diagram = items.nextElement();
                if (items.hasMoreElements()) return;
                boolean alreadyOpen = frame.getDiagramInternalFrame(diagram) != null;
                frame.findInExplorer(diagram);
                DiagramInternalFrame window = frame.addDiagramInternalFrame(diagram);
                if (window == null || alreadyOpen) return;
                window.setMaximum(true);
                frame.validate();
                attach(window);
            } finally { items.close(); }
        } finally { db.commitTrans(); }
    }
}
