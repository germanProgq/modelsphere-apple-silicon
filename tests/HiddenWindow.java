import sun.awt.AWTAccessor;
import sun.lwawt.LWWindowPeer;
import sun.lwawt.macosx.CPlatformWindow;

final class HiddenWindow {
    private static native void hide(long ptr);

    static void enable() {
        System.load(System.getProperty("modelsphere.testLibrary"));
        ModelSphereMac.beforeShow = frame -> {
            frame.setAutoRequestFocus(false);
            frame.addNotify();
            LWWindowPeer peer = (LWWindowPeer)AWTAccessor.getComponentAccessor().getPeer(frame);
            CPlatformWindow window = (CPlatformWindow)peer.getPlatformWindow();
            window.execute(HiddenWindow::hide);
        };
    }
}
