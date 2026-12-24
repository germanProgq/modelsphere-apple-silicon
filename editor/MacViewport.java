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
    private static final int TICK = 12;
    private final DiagramView view;
    private final MouseWheelListener fallback;
    private final MagnificationListener pinch;
    private final Timer timer;
    private JViewport viewport;
    private boolean autoFit;
    private boolean writing;
    private double pending;
    private Point cursor;

    private MacViewport(DiagramView view, MouseWheelListener fallback) {
        this.view = view;
        this.fallback = fallback;
        timer = new Timer(TICK, e -> commit());
        timer.setRepeats(false);
        pinch = event -> {
            Point point = view.getMousePosition();
            if (point == null || viewport == null) return;
            zoom(event.getMagnification(),point,true);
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
        state.timer.stop();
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
        if (state != null && state.viewport != null) state.fit();
    }

    static void changed(DiagramView view) {
        MacViewport state = of(view);
        if (state == null || state.writing) return;
        state.autoFit = false;
        state.pending = 0;
        state.timer.stop();
        GestureLayer.invalidate(view);
    }

    private void fit() {
        pending = 0;
        autoFit = true;
        timer.stop();
        commit();
    }

    @Override public void componentResized(ComponentEvent event) {
        if (autoFit && !timer.isRunning()) timer.start();
    }

    @Override public void mouseWheelMoved(MouseWheelEvent event) {
        if (viewport == null || event.isConsumed()) {
            if (!event.isConsumed()) fallback.mouseWheelMoved(event);
            return;
        }
        double ticks = event.getPreciseWheelRotation();
        if (!Double.isFinite(ticks) || ticks == 0) return;
        if (event.isControlDown() || event.isMetaDown()) {
            zoom(-ticks * .10,event.getPoint(),false);
            event.consume();
        } else if (event.isShiftDown()) {
            Point p = viewport.getViewPosition();
            int max = Math.max(0,view.getWidth()-viewport.getWidth());
            int x = Math.max(0,Math.min(max,p.x+(int)Math.round(ticks*20)));
            viewport.setViewPosition(new Point(x,p.y));
            event.consume();
        } else {
            fallback.mouseWheelMoved(event);
        }
    }

    private void zoom(double delta, Point point, boolean pinchGesture) {
        if (!Double.isFinite(delta)) return;
        autoFit = false;
        double initial = pending == 0 ? view.getZoomFactor() : pending;
        pending = ViewportMath.clamp(pinchGesture ? initial * Math.exp(delta) : initial + delta);
        cursor = SwingUtilities.convertPoint(view,point,viewport);
        if (!timer.isRunning()) timer.start();
    }

    private void commit() {
        if (viewport == null || viewport != view.getParent()) return;
        Dimension extent = viewport.getExtentSize();
        Rectangle page = view.getModel().getDrawingArea();
        if (page == null || page.isEmpty() || extent.width < 2 || extent.height < 2) return;
        if (!autoFit && pending == 0) return;
        float factor = (float)(autoFit ? ViewportMath.fit(page,extent) : pending);
        pending = 0;
        float old = view.getZoomFactor();
        if (factor == old) return;
        Point prior = viewport.getViewPosition();
        applyZoom(view,factor,view.isShowing());
        viewport.setViewPosition(autoFit ? new Point() :
            ViewportMath.anchor(prior,cursor,old,factor,view.getSize(),viewport.getExtentSize()));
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
