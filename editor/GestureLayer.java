package org.modelsphere.jack.graphic;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.Timer;
import java.lang.ref.WeakReference;

final class GestureLayer {
    private static final int SETTLE = 105;
    private static final long PIXEL_LIMIT = 5_000_000L;
    private static final ThreadLocal<Snapshot> LAST = new ThreadLocal<>();
    private final DiagramView view;

    private static final class Snapshot {
        final WeakReference<DiagramView> owner;
        final WeakReference<BufferedImage> pixels;
        final int width;
        final int height;
        final int mode;
        final int flags;
        final float scale;

        Snapshot(DiagramView view, BufferedImage image, int w, int h, int mode, int flags) {
            owner = new WeakReference<>(view);
            pixels = new WeakReference<>(image);
            width = w;
            height = h;
            this.mode = mode;
            this.flags = flags;
            scale = view.getZoomFactor();
        }
    }

    static void forget() { LAST.remove(); }

    static void remember(DiagramView view, Graphics2D g, BufferedImage image, int mode, int flags) {
        Rectangle clip = g.getClipBounds();
        Dimension size = view.getPreferredSize();
        if (clip.x != 0 || clip.y != 0 || clip.width < size.width || clip.height < size.height) return;
        int density = (int)FrameBuffer.pixelScale(g);
        LAST.set(new Snapshot(view,image,size.width*density,size.height*density,mode,flags));
    }

    private void borrow() {
        Snapshot prior = LAST.get();
        if (prior == null || prior.owner.get() != view || prior.scale != view.getZoomFactor()) return;
        forget();
        BufferedImage page = FrameBuffer.claim(prior.pixels.get());
        if (page == null) return;
        image = page;
        sourceWidth = prior.width;
        sourceHeight = prior.height;
        mode = prior.mode;
        flags = prior.flags;
        reference = prior.scale;
    }

    private int sourceWidth;
    private int sourceHeight;
    private final Timer finish;
    private BufferedImage image;
    private int mode;
    private int flags;
    private float reference;

    private GestureLayer(DiagramView view) {
        this.view = view;
        finish = new Timer(SETTLE, e -> clear(true));
        finish.setRepeats(false);
    }

    static void begin(DiagramView view) {
        GestureLayer layer = (GestureLayer)view.getClientProperty(GestureLayer.class);
        if (layer == null) {
            layer = new GestureLayer(view);
            layer.borrow();
            view.putClientProperty(GestureLayer.class,layer);
        }
        layer.finish.restart();
    }

    static void invalidate(DiagramView view) {
        forget();
        GestureLayer current = (GestureLayer)view.getClientProperty(GestureLayer.class);
        if (current != null) current.clear(current.image != null);
    }

    static void dispose(DiagramView view) {
        forget();
        GestureLayer current = (GestureLayer)view.getClientProperty(GestureLayer.class);
        if (current != null) current.clear(false);
    }

    private void clear(boolean repaint) {
        finish.stop();
        view.putClientProperty(GestureLayer.class,null);
        if (image != null) image.flush();
        image = null;
        if (repaint) view.repaint();
    }

    static void paint(Diagram diagram, Graphics screen, DiagramView view, int mode, int flags,
                      int left, int right, int top, int bottom) {
        GestureLayer layer = (GestureLayer)view.getClientProperty(GestureLayer.class);
        if (layer != null && FrameBuffer.supported((Graphics2D)screen)
                && layer.draw(diagram,(Graphics2D)screen,mode,flags)) return;
        RetinaCanvas.paint(diagram,screen,view,mode,flags,left,right,top,bottom);
    }

    private boolean draw(Diagram diagram, Graphics2D target, int drawingMode, int renderFlags) {
        Rectangle page = diagram.getDrawingArea();
        float zoom = view.getZoomFactor();
        if (page == null || page.isEmpty() || page.width > 16000 || page.height > 16000) return false;
        if (image == null || drawingMode != mode || renderFlags != flags
                || zoom > reference * 1.65 || zoom < reference * .5) {
            if (image != null) image.flush();
            mode = drawingMode;
            flags = renderFlags;
            reference = zoom;
            image = capture(diagram,target,page,zoom);
            if (image == null) return false;
            sourceWidth = image.getWidth();
            sourceHeight = image.getHeight();
        }
        Graphics2D g = (Graphics2D)target.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image,0,0,Math.round(page.width*zoom),Math.round(page.height*zoom),
                        0,0,sourceWidth,sourceHeight,null);
        } finally {
            g.dispose();
        }
        return true;
    }

    private BufferedImage capture(Diagram diagram, Graphics2D target, Rectangle page, float zoom) {
        double density = Math.min(FrameBuffer.pixelScale(target),
                Math.sqrt(PIXEL_LIMIT / ((double)page.width * page.height)) / zoom);
        if (density < .85 || zoom * Math.min(page.width,page.height) < 1) return null;
        int width = (int)Math.ceil(page.width * zoom * density);
        int height = (int)Math.ceil(page.height * zoom * density);
        BufferedImage layer = new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = layer.createGraphics();
        try {
            g.setRenderingHints(target.getRenderingHints());
            g.setFont(target.getFont());
            g.setStroke(target.getStroke());
            g.setPaint(target.getPaint());
            g.scale(density,density);
            g.setClip(0,0,(int)Math.ceil(page.width*zoom),(int)Math.ceil(page.height*zoom));
            RetinaCanvas.paint(diagram,g,view,mode,flags,0,page.width,0,page.height);
        } finally {
            g.dispose();
        }
        return layer;
    }
}
