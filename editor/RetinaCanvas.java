package org.modelsphere.jack.graphic;

import java.awt.Graphics;
import java.awt.Graphics2D;
import org.modelsphere.jack.srtool.graphic.ApplicationDiagram;
import org.modelsphere.sms.be.db.DbBEDiagram;
import static java.awt.RenderingHints.*;

final class RetinaCanvas {
    private static final float MIN_VECTOR_ZOOM = 0.5f;
    private static final float MAX_VECTOR_ZOOM = 1.5f;
    private static final int CLIP_PADDING = 3;

    private RetinaCanvas() {}

    static void configure(Graphics2D g) {
        g.setRenderingHint(KEY_ANTIALIASING, VALUE_ANTIALIAS_ON);
        g.setRenderingHint(KEY_TEXT_ANTIALIASING, VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(KEY_RENDERING, VALUE_RENDER_QUALITY);
        g.setRenderingHint(KEY_STROKE_CONTROL, VALUE_STROKE_PURE);
    }

    private static boolean isProcessView(Diagram diagram, DiagramView view) {
        return diagram instanceof ApplicationDiagram && diagram.getMainView() == view
                && ((ApplicationDiagram) diagram).getDiagramGO() instanceof DbBEDiagram;
    }

    static DiagramView configureSelection(Graphics2D g, DiagramView view) {
        return configureScale(g,view,isProcessView(view.getModel(),view));
    }

    private static DiagramView configureScale(Graphics2D g, DiagramView view, boolean process) {
        configure(g);
        float zoom = view.getZoomFactor();
        if (!process || zoom < MIN_VECTOR_ZOOM || zoom > MAX_VECTOR_ZOOM) return view;
        g.setRenderingHint(KEY_FRACTIONALMETRICS, VALUE_FRACTIONALMETRICS_ON);
        g.scale(zoom,zoom);
        return null;
    }

    private static void draw(Diagram diagram, Graphics2D g, DiagramView view, boolean process,
                             int mode, int flags, int left, int right, int top, int bottom) {
        if (configureScale(g,view,process) == null) {
            float zoom = view.getZoomFactor();
            int extra = Math.max(0, (int) Math.ceil(CLIP_PADDING / zoom) - CLIP_PADDING);
            diagram.paint(g, null, mode, flags, left - extra, right + extra, top - extra, bottom + extra);
        } else {
            diagram.paint(g, view, mode, flags, left, right, top, bottom);
        }
    }

    static void paint(Diagram diagram, Graphics screen, DiagramView view, int mode, int flags,
                      int left, int right, int top, int bottom) {
        Graphics2D target = (Graphics2D) screen;
        boolean process = isProcessView(diagram, view);
        if (process && FrameBuffer.supported(target)) {
            java.awt.image.BufferedImage buffer = FrameBuffer.render(target, layer ->
                    draw(diagram, layer, view, true, mode, flags, left, right, top, bottom));
            GestureLayer.remember(view,target,buffer,mode,flags);
            return;
        }
        Graphics2D direct = (Graphics2D) target.create();
        try {
            draw(diagram, direct, view, process, mode, flags, left, right, top, bottom);
        } finally {
            direct.dispose();
        }
    }
}
