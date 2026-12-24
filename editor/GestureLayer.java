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
        final Rectangle bounds;
        final int density;
        final int mode;
        final int flags;
        final float scale;

        Snapshot(DiagramView view, BufferedImage image, Rectangle bounds, int density, int mode, int flags) {
            owner = new WeakReference<>(view);
            pixels = new WeakReference<>(image);
            this.bounds = bounds;
            this.density = density;
            this.mode = mode;
            this.flags = flags;
            scale = view.getZoomFactor();
        }
    }

    static void forget() { LAST.remove(); }

    static void remember(DiagramView view, Graphics2D g, BufferedImage image, int mode, int flags) {
        Rectangle clip = g.getClipBounds();
        Rectangle visible = view.getVisibleRect();
        if (visible.isEmpty() || !clip.contains(visible)) return;
        LAST.set(new Snapshot(view, image, clip, (int)FrameBuffer.pixelScale(g), mode, flags));
    }

    private void borrow() {
        Snapshot prior = LAST.get();
        if (prior == null || prior.owner.get() != view || prior.scale != view.getZoomFactor()) return;
        forget();
        BufferedImage page = FrameBuffer.claim(prior.pixels.get());
        if (page == null) return;
        image = page;
        source = prior.bounds;
        density = prior.density;
        mode = prior.mode;
        flags = prior.flags;
        reference = prior.scale;
    }

    private Rectangle source;
    private double density;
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

    static Rectangle captureBounds(Rectangle page, Rectangle visible) {
        int padX = visible.width / 4;
        int padY = visible.height / 4;
        Rectangle padded = new Rectangle(visible.x - padX, visible.y - padY,
                visible.width + padX * 2, visible.height + padY * 2);
        return page.intersection(padded);
    }

    static boolean covers(Rectangle region, Rectangle clip, double ratio) {
        return region.x * ratio <= clip.x && region.y * ratio <= clip.y
                && region.getMaxX() * ratio >= clip.getMaxX()
                && region.getMaxY() * ratio >= clip.getMaxY();
    }

    private boolean draw(Diagram diagram, Graphics2D target, int drawingMode, int renderFlags) {
        Rectangle page = diagram.getDrawingArea();
        if (page == null || page.isEmpty()) return false;
        float zoom = view.getZoomFactor();
        Rectangle clip = target.getClipBounds();
        double ratio = image == null ? 1 : zoom / (double)reference;
        if (image == null || drawingMode != mode || renderFlags != flags
                || ratio > 1.65 || ratio < .5 || !covers(source, clip, ratio)) {
            if (image != null) image.flush();
            mode = drawingMode;
            flags = renderFlags;
            reference = zoom;
            ratio = 1;
            Rectangle visible = view.getVisibleRect();
            Rectangle scaled = new Rectangle(0, 0, (int)Math.ceil(page.width * (double)zoom),
                    (int)Math.ceil(page.height * (double)zoom));
            source = captureBounds(scaled, visible.contains(clip) ? visible : clip);
            image = capture(diagram, target, zoom);
            if (image == null) return false;
        }
        project(target, image, source, density, ratio);
        return true;
    }

    static void project(Graphics2D target, BufferedImage image, Rectangle source, double density, double ratio) {
        Graphics2D g = (Graphics2D)target.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.scale(ratio, ratio);
            g.translate(source.x, source.y);
            g.clipRect(0, 0, source.width, source.height);
            g.scale(1 / density, 1 / density);
            int width = (int)Math.ceil(source.width * density);
            int height = (int)Math.ceil(source.height * density);
            g.drawImage(image, 0, 0, width, height, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
    }

    private BufferedImage capture(Diagram diagram, Graphics2D target, float zoom) {
        if (source.isEmpty()) return null;
        density = Math.min(FrameBuffer.pixelScale(target),
                Math.sqrt(PIXEL_LIMIT / (source.getWidth() * source.height)));
        if (density < .85) return null;
        int width = (int)Math.ceil(source.width * density);
        int height = (int)Math.ceil(source.height * density);
        BufferedImage layer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = layer.createGraphics();
        try {
            g.setRenderingHints(target.getRenderingHints());
            g.setFont(target.getFont());
            g.setStroke(target.getStroke());
            g.setPaint(target.getPaint());
            g.scale(density, density);
            g.translate(-source.x, -source.y);
            g.setClip(source);
            RetinaCanvas.paint(diagram, g, view, mode, flags, (int)(source.x / zoom),
                    (int)Math.ceil(source.getMaxX() / zoom), (int)(source.y / zoom),
                    (int)Math.ceil(source.getMaxY() / zoom));
        } finally {
            g.dispose();
        }
        return layer;
    }
}
