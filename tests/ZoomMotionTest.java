package org.modelsphere.jack.graphic;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.concurrent.FutureTask;
import java.awt.print.PageFormat;
import javax.swing.*;
import org.modelsphere.jack.preference.PropertiesManager;

public final class ZoomMotionTest extends Diagram {
    private final DiagramView view;
    private final JViewport pane;
    private static final int CMD = InputEvent.META_DOWN_MASK;
    private static final int CTRL = InputEvent.CTRL_DOWN_MASK;
    private static final int SHIFT = InputEvent.SHIFT_DOWN_MASK;

    private ZoomMotionTest() {
        setDrawingArea(new PageFormat(), 100, new Dimension(20, 20));
        view = new DiagramView(this);
        JScrollPane scroll = new JScrollPane(view);
        scroll.setSize(800, 600);
        scroll.doLayout();
        pane = scroll.getViewport();
        MacViewport.attach(view);
        view.setZoomFactor(1);
        pane.setViewPosition(new Point(400, 300));
    }

    @Override public DiagramView getMainView() { return view; }
    @Override protected String getStringPageNo(int row, int col, Dimension pages) { return ""; }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private void wheel(int modifiers, double ticks, int x, int y) {
        Point offset = pane.getViewPosition();
        MouseWheelEvent event = new MouseWheelEvent(view, MouseWheelEvent.MOUSE_WHEEL,
            System.currentTimeMillis(), modifiers, x + offset.x, y + offset.y, x, y,
            0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, (int)ticks, ticks);
        view.dispatchEvent(event);
        require(event.isConsumed(), "Wheel not handled");
    }

    private void position(int x, int y) {
        require(pane.getViewPosition().equals(new Point(x,y)),
            "Expected " + x + "," + y + " got " + pane.getViewPosition());
    }

    private void gridAndPointer() {
        view.setZoomFactor(.20f);
        Rectangle initial = new Rectangle(30,25,120,65);
        require(new Grid().snapTo(view,initial).equals(initial),"Snap before first paint");
        view.setZoomFactor(8f);
        MouseEvent release = DragPreview.pointer(view,button(MouseEvent.MOUSE_RELEASED,161,161),87,87);
        require(release.getPoint().equals(new Point(20,20)),"Absolute endpoint hit test drift");
        view.setZoomFactor(1);
        pane.setViewPosition(new Point(400,300));
    }

    private void pan() {
        for (int i = 0; i < 10; i++) {
            wheel(SHIFT, .01, 200, 200);
            wheel(0, -.01, 200, 200);
        }
        position(402, 298);
        view.setZoomFactor(2);
        pane.setViewPosition(new Point(400, 300));
        wheel(0, .5, 100, 100);
        wheel(SHIFT, -.5, 100, 100);
        position(390, 310);
        wheel(0, -1000, 100, 100);
        wheel(SHIFT, -1000, 100, 100);
        position(0, 0);
    }

    private void zoom() {
        view.setZoomFactor(1);
        pane.setViewPosition(new Point(400, 300));
        wheel(CTRL, -1, 100, 200);
        wheel(CMD, 1, 320, 310);
    }

    private void checkZoom() {
        require(Math.abs(view.getZoomFactor() - 1) < 1e-6, "Zoom reversal");
        position(380, 290);
        view.setZoomFactor(.1f);
        wheel(CMD, 1, 100, 100);
    }

    private void checkLowZoom() {
        require(view.getZoomFactor() > .09f && view.getZoomFactor() < .1f, "Low zoom jump");
        wheel(CTRL, -1, 150, 100);
        view.setZoomFactor(.5f);
    }

    private MouseEvent button(int id, int x, int y) {
        return new MouseEvent(view,id,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1);
    }

    private void dragStart() {
        view.setZoomFactor(1);
        pane.setViewPosition(new Point(400,300));
        wheel(CTRL,-1,100,200);
        MouseEvent down = button(MouseEvent.MOUSE_PRESSED,500,500);
        MacViewport.beforePress(view,down);
        require(view.getZoomFactor() == 1.1f, "Pending zoom delayed into drag");
        require(down.getPoint().equals(new Point(550,550)), "Wrong drag origin");
        position(450,350);
        wheel(CMD,-1,100,200);
    }

    private void dragEnd() {
        require(view.getZoomFactor() == 1.1f, "Command scroll changed zoom mid-drag");
        position(450,350);
        MacViewport.afterRelease(view,button(MouseEvent.MOUSE_RELEASED,550,550));
        wheel(CTRL,1,100,200);
    }

    private void afterDrag() {
        require(view.getZoomFactor() == 1f, "Zoom disabled after drag");
        position(400,300);
        wheel(CMD,-2,100,200);
        MacViewport.refit(view);
    }

    private void checkFit() {
        float fit = (float)ViewportMath.fit(getDrawingArea(),pane.getExtentSize());
        require(view.getZoomFactor() == fit, "Fit failed to cancel pending zoom");
        position(0,0);
    }

    public static void main(String[] args) throws Exception {
        FutureTask<ZoomMotionTest> setup = new FutureTask<>(() -> {
            PropertiesManager.installDefaultPropertiesSet();
            return new ZoomMotionTest();
        });
        SwingUtilities.invokeAndWait(setup);
        ZoomMotionTest test = setup.get();
        try {
            SwingUtilities.invokeAndWait(test::gridAndPointer);
            SwingUtilities.invokeAndWait(test::pan);
            SwingUtilities.invokeAndWait(test::zoom);
            SwingUtilities.invokeAndWait(test::checkZoom);
            SwingUtilities.invokeAndWait(test::checkLowZoom);
            SwingUtilities.invokeAndWait(() -> require(test.view.getZoomFactor() == .5f,
                "Queued wheel overrode toolbar zoom"));
            SwingUtilities.invokeAndWait(test::dragStart);
            SwingUtilities.invokeAndWait(test::dragEnd);
            SwingUtilities.invokeAndWait(test::afterDrag);
            SwingUtilities.invokeAndWait(test::checkFit);
        } finally {
            SwingUtilities.invokeAndWait(test.view::delete);
        }
        System.out.println("PASS fractional pan, moving zoom anchor, low zoom, drag stability and refit");
    }
}
