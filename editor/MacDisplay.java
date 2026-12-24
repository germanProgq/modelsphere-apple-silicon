import java.awt.EventQueue;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.Field;
import sun.awt.AWTAccessor;
import sun.awt.CGraphicsDevice;
import sun.awt.DisplayChangedListener;
import sun.java2d.SunGraphicsEnvironment;
import sun.java2d.SurfaceData;
import sun.lwawt.LWWindowPeer;

final class MacDisplay implements DisplayChangedListener {
    private static final MacDisplay LISTENER = new MacDisplay();
    private static native int modeScale(int displayID);

    private MacDisplay() {}

    static void install() {
        try {
            File resources = new File(MacDisplay.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).getParentFile();
            File library = new File(resources.getParentFile(), "Frameworks/libModelSphereDisplay.dylib");
            System.load(library.getCanonicalPath());
            GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
            if (environment instanceof SunGraphicsEnvironment) {
                ((SunGraphicsEnvironment) environment).addDisplayChangedListener(LISTENER);
                syncScreens(environment);
            }
        } catch (Exception | LinkageError error) {
            System.err.println("Using the default screen scale: " + error);
        }
    }

    @Override public void displayChanged() {
        if (syncScreens(GraphicsEnvironment.getLocalGraphicsEnvironment())) {
            EventQueue.invokeLater(MacDisplay::refreshStaleSurfaces);
        }
    }

    private static boolean syncScreens(GraphicsEnvironment environment) {
        boolean corrected = false;
        for (GraphicsDevice device : environment.getScreenDevices()) {
            if (!(device instanceof CGraphicsDevice)) continue;
            try {
                corrected |= syncScale((CGraphicsDevice) device);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                System.err.println("Could not update the screen scale: " + error);
            }
        }
        return corrected;
    }

    private static boolean syncScale(CGraphicsDevice device) throws ReflectiveOperationException {
        if (device.getScaleFactor() != 1 || modeScale(device.getCGDisplayID()) != 2) return false;
        Field scale = CGraphicsDevice.class.getDeclaredField("scale");
        scale.setAccessible(true);
        scale.setInt(device, 2);
        return true;
    }

    private static void refreshStaleSurfaces() {
        for (Window window : Window.getWindows()) {
            if (!window.isShowing()) continue;
            Object peer = AWTAccessor.getComponentAccessor().getPeer(window);
            if (!(peer instanceof LWWindowPeer)) continue;
            LWWindowPeer nativeWindow = (LWWindowPeer) peer;
            SurfaceData surface = nativeWindow.getSurfaceData();
            if (surface == null || !surface.isValid()) continue;
            GraphicsDevice device = window.getGraphicsConfiguration().getDevice();
            if (device instanceof CGraphicsDevice
                    && surface.getDefaultScale() != ((CGraphicsDevice) device).getScaleFactor()) {
                nativeWindow.displayChanged();
            }
        }
    }

    @Override public void paletteChanged() {}
}
