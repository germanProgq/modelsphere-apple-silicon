import com.apple.eawt.FullScreenAdapter;
import com.apple.eawt.FullScreenUtilities;
import com.apple.eawt.AppEvent.FullScreenEvent;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.util.Arrays;
import org.modelsphere.jack.preference.PropertiesManager;
import org.modelsphere.jack.preference.PropertiesSet;
import org.modelsphere.jack.srtool.DefaultMainFrame;
import sun.awt.DisplayChangedListener;
import sun.java2d.SunGraphicsEnvironment;

final class ScreenPlacement {
    private static final int MIN_WIDTH = 300;
    private static final int MIN_HEIGHT = 200;
    private static final int SIDE_MARGIN = 28;
    private static final int VERTICAL_MARGIN = 12;

    private ScreenPlacement() {}

    static void install(DefaultMainFrame frame) {
        GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        apply(frame, savedBounds(), environment);
        if (environment instanceof SunGraphicsEnvironment) {
            MonitorListener.watch(frame, (SunGraphicsEnvironment) environment);
        }
    }

    private static Rectangle savedBounds() {
        PropertiesSet preferences = PropertiesManager.APPLICATION_PROPERTIES_SET;
        if (preferences == null) return null;
        Class<DefaultMainFrame> key = DefaultMainFrame.class;
        Integer x = preferences.getPropertyInteger(key, DefaultMainFrame.PROPERTY_X, null);
        if (x == null) return null;
        Integer y = preferences.getPropertyInteger(key, DefaultMainFrame.PROPERTY_Y, null);
        Integer width = preferences.getPropertyInteger(key, DefaultMainFrame.PROPERTY_WIDTH, null);
        Integer height = preferences.getPropertyInteger(key, DefaultMainFrame.PROPERTY_HEIGHT, null);
        if (y == null || width == null || height == null) return null;
        return new Rectangle(x, y, width, height);
    }

    private static void apply(Frame frame, Rectangle requested, GraphicsEnvironment environment) {
        GraphicsDevice primary = environment.getDefaultScreenDevice();
        Rectangle[] otherScreens = Arrays.stream(environment.getScreenDevices())
            .filter(device -> device != primary)
            .map(ScreenPlacement::workArea)
            .toArray(Rectangle[]::new);
        Rectangle bounds = place(requested, workArea(primary), otherScreens);
        if (!bounds.equals(frame.getBounds())) frame.setBounds(bounds);
    }

    private static Rectangle workArea(GraphicsDevice device) {
        GraphicsConfiguration configuration = device.getDefaultConfiguration();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
        return usable(configuration.getBounds(), insets);
    }

    static Rectangle usable(Rectangle display, Insets insets) {
        int width = display.width - insets.left - insets.right;
        int height = display.height - insets.top - insets.bottom;
        if (width <= 0 || height <= 0) return new Rectangle(display);
        return new Rectangle(display.x + insets.left, display.y + insets.top, width, height);
    }

    static Rectangle place(Rectangle saved, Rectangle primary, Rectangle... otherScreens) {
        if (saved == null || saved.width < MIN_WIDTH || saved.height < MIN_HEIGHT) {
            int dx = Math.min(SIDE_MARGIN, Math.max(0, (primary.width - MIN_WIDTH) / 2));
            int dy = Math.min(VERTICAL_MARGIN, Math.max(0, (primary.height - MIN_HEIGHT) / 2));
            return new Rectangle(primary.x + dx, primary.y + dy,
                primary.width - 2 * dx, primary.height - 2 * dy);
        }
        Rectangle screen = primary;
        long overlap = overlap(saved, primary);
        for (Rectangle candidate : otherScreens) {
            long area = overlap(saved, candidate);
            if (area > overlap) {
                overlap = area;
                screen = candidate;
            }
        }
        int width = Math.min(screen.width, saved.width);
        int height = Math.min(screen.height, saved.height);
        int spareX = screen.width - width;
        int spareY = screen.height - height;
        int x = overlap == 0 ? screen.x + spareX / 2 : clamp(saved.x, screen.x, spareX);
        int y = overlap == 0 ? screen.y + spareY / 2 : clamp(saved.y, screen.y, spareY);
        return new Rectangle(x, y, width, height);
    }

    private static long overlap(Rectangle frame, Rectangle screen) {
        Rectangle intersection = screen.intersection(frame);
        return intersection.isEmpty() ? 0 : (long) intersection.width * intersection.height;
    }

    private static int clamp(int position, int origin, int spare) {
        return Math.max(origin, Math.min(position, origin + spare));
    }

    private static final class MonitorListener extends FullScreenAdapter implements DisplayChangedListener {
        private final Frame frame;
        private final SunGraphicsEnvironment environment;
        private boolean fullScreen;

        private MonitorListener(Frame frame, SunGraphicsEnvironment environment) {
            this.frame = frame;
            this.environment = environment;
        }

        static void watch(Frame frame, SunGraphicsEnvironment environment) {
            MonitorListener listener = new MonitorListener(frame, environment);
            FullScreenUtilities.addFullScreenListenerTo(frame, listener);
            environment.addDisplayChangedListener(listener);
        }

        @Override public void windowEnteringFullScreen(FullScreenEvent event) {
            fullScreen = true;
        }

        @Override public void windowExitedFullScreen(FullScreenEvent event) {
            fullScreen = false;
            displayChanged();
        }

        @Override public void displayChanged() {
            EventQueue.invokeLater(() -> {
                if (!frame.isShowing()) return;
                if (!fullScreen && frame.getExtendedState() == Frame.NORMAL
                        && frame.getGraphicsConfiguration().getDevice().getFullScreenWindow() != frame) {
                    apply(frame, frame.getBounds(), environment);
                }
                frame.repaint();
            });
        }

        @Override public void paletteChanged() {}
    }
}
