package org.modelsphere.jack.graphic;

import com.apple.eawt.event.GestureUtilities;
import com.apple.eawt.event.MagnificationListener;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import org.modelsphere.jack.actions.AbstractActionsStore;
import org.modelsphere.jack.srtool.ApplicationContext;
import org.modelsphere.jack.srtool.actions.ZoomAction;

public final class MacViewport extends ComponentAdapter implements MouseWheelListener {
    private static final double WHEEL_STEP = Math.log1p(.10);
    private static final int UNIT_PIXELS = 20;
    private final DiagramView view;
    private final MouseWheelListener fallback;
    private final MagnificationListener pinch;
    private JViewport viewport;
    private boolean autoFit;
    private boolean writing;
    private boolean pressed;
    private boolean scheduled;
    private boolean fitAfterRelease;
    private ViewportMath.Motion motion;

    private MacViewport(DiagramView view, MouseWheelListener fallback) {
        this.view = view;
        this.fallback = fallback;
        pinch = event -> {
            if (pressed) {
                event.consume();
                return;
            }
            Point point = view.getMousePosition();
            if (point == null || viewport == null) return;
            zoom(event.getMagnification(),point);
            event.consume();
        };
    }

    static void install(DiagramView view, MouseWheelListener fallback) {
        MacViewport state = new MacViewport(view,fallback);
        view.putClientProperty(MacViewport.class,state);
        view.addMouseWheelListener(state);
    }

    private static MacViewport of(DiagramView view) {
        return (MacViewport)view.getClientProperty(MacViewport.class);
    }

    static void dispose(DiagramView view) {
        MacViewport state = of(view);
        if (state == null) return;
        state.scheduled = false;
        GestureLayer.dispose(view);
        if (state.viewport != null) state.viewport.removeComponentListener(state);
        GestureUtilities.removeGestureListenerFrom(view,state.pinch);
        view.removeMouseWheelListener(state);
        view.putClientProperty(MacViewport.class,null);
    }

    public static void attach(DiagramView view) {
        MacViewport state = of(view);
        if (state == null || !(view.getParent() instanceof JViewport)) return;
        if (state.viewport == null) {
            state.viewport = (JViewport)view.getParent();
            state.viewport.addComponentListener(state);
            GestureUtilities.addGestureListenerTo(view,state.pinch);
            state.fit();
        }
    }

    public static void refit(DiagramView view) {
        MacViewport state = of(view);
        if (state != null && state.viewport != null && !locked(view)) state.fit();
    }

    static boolean locked(DiagramView view) {
        MacViewport state = of(view);
        return state != null && state.pressed
            && view.getCurrentTool() instanceof org.modelsphere.jack.graphic.tool.SelectTool;
    }

    static boolean changing(DiagramView view) {
        MacViewport state = of(view);
        return state != null && state.writing;
    }

    static void changed(DiagramView view) {
        MacViewport state = of(view);
        if (state == null || state.writing) return;
        state.autoFit = false;
        state.motion = null;
        state.scheduled = false;
        GestureLayer.invalidate(view);
    }

    static void beforePress(DiagramView view, MouseEvent event) {
        MacViewport state = of(view);
        if (state == null || state.viewport == null) return;
        Point before = state.viewport.getViewPosition();
        state.flush();
        Point after = state.viewport.getViewPosition();
        event.translatePoint(after.x-before.x,after.y-before.y);
        if (SwingUtilities.isLeftMouseButton(event)) state.pressed = true;
    }

    static void afterRelease(DiagramView view, MouseEvent event) {
        MacViewport state = of(view);
        if (state == null || !SwingUtilities.isLeftMouseButton(event)) return;
        state.pressed = false;
        if (state.fitAfterRelease && state.autoFit) state.schedule();
        state.fitAfterRelease = false;
    }

    private void fit() {
        autoFit = true;
        motion = null;
        scheduled = true;
        flush();
    }

    @Override public void componentResized(ComponentEvent event) {
        if (!autoFit) return;
        if (pressed) fitAfterRelease = true;
        else schedule();
    }

    private void schedule() {
        if (scheduled) return;
        scheduled = true;
        SwingUtilities.invokeLater(this::flush);
    }

    @Override public void mouseWheelMoved(MouseWheelEvent event) {
        if (event.isConsumed()) return;
        if (viewport == null || viewport != view.getParent()) {
            fallback.mouseWheelMoved(event);
            return;
        }
        double ticks = event.getPreciseWheelRotation();
        if (!Double.isFinite(ticks) || ticks == 0) return;
        if (event.isControlDown() || event.isMetaDown()) {
            if (!pressed && (event.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) == 0)
                zoom(-ticks * WHEEL_STEP,event.getPoint());
        } else {
            pan(event,ticks);
        }
        event.consume();
    }

    private ViewportMath.Motion current() {
        Point offset = viewport.getViewPosition();
        float factor = view.getZoomFactor();
        if (motion != null && (float)motion.scale == factor && motion.position().equals(offset))
            return motion;
        return new ViewportMath.Motion(offset,factor);
    }

    private void pan(MouseWheelEvent event, double ticks) {
        flush();
        boolean horizontal = event.isShiftDown();
        Dimension extent = viewport.getExtentSize();
        double step = event.getScrollType() == MouseWheelEvent.WHEEL_BLOCK_SCROLL
            ? (horizontal ? extent.width : extent.height)
            : UNIT_PIXELS * (double)Math.max(1,event.getScrollAmount());
        double distance = ticks * step;
        motion = current().pan(horizontal ? distance : 0,horizontal ? 0 : distance,
                               view.getSize(),extent);
        viewport.setViewPosition(motion.position());
    }

    private void zoom(double delta, Point point) {
        if (!Double.isFinite(delta) || delta == 0) return;
        Rectangle page = view.getModel().getDrawingArea();
        if (page == null || page.isEmpty()) return;
        Point cursor = SwingUtilities.convertPoint(view,point,viewport);
        ViewportMath.Motion initial = scheduled && !autoFit ? motion : current();
        motion = initial.zoom(delta,cursor);
        autoFit = false;
        schedule();
    }

    private void flush() {
        if (!scheduled) return;
        scheduled = false;
        if (viewport == null || viewport != view.getParent()) return;
        Dimension extent = viewport.getExtentSize();
        Rectangle page = view.getModel().getDrawingArea();
        if (page == null || page.isEmpty() || extent.width < 2 || extent.height < 2) return;
        float factor = (float)(autoFit ? ViewportMath.fit(page,extent) : motion.scale);
        boolean changed = factor != view.getZoomFactor();
        if (changed) applyZoom(view,factor,view.isShowing());
        if (autoFit) motion = new ViewportMath.Motion(new Point(),factor);
        motion = motion.pan(0,0,view.getSize(),viewport.getExtentSize());
        viewport.setViewPosition(motion.position());
        if (!changed) return;
        AbstractActionsStore actions = ApplicationContext.getActionStore();
        if (actions == null) return;
        ZoomAction zoom = (ZoomAction)actions.getAction(AbstractActionsStore.ZOOM_IN);
        if (zoom != null) zoom.updateZoomCombo();
    }

    static void applyZoom(DiagramView view, float factor, boolean interactive) {
        MacViewport state = of(view);
        if (interactive) GestureLayer.begin(view);
        state.writing = true;
        try {
            view.setZoomFactor(factor);
        } finally {
            state.writing = false;
        }
    }
}
