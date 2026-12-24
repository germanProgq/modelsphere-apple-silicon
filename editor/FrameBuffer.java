package org.modelsphere.jack.graphic;

import java.awt.AlphaComposite;
import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.print.PrinterGraphics;
import java.lang.ref.SoftReference;
import java.util.function.Consumer;

final class FrameBuffer {
    private static final long MAX_PIXELS = 12_000_000L;
    private static final int GROWTH_STEP = 128;
    private static final ThreadLocal<SoftReference<BufferedImage>> CACHE = new ThreadLocal<>();

    private FrameBuffer() {}

    static BufferedImage claim(BufferedImage image) {
        SoftReference<BufferedImage> surface = CACHE.get();
        if (surface == null || image == null || surface.get() != image) return null;
        CACHE.remove();
        image.setAccelerationPriority(1f);
        return image;
    }

    private static AffineTransform deviceTransform(Graphics2D graphics) {
        if (graphics instanceof sun.java2d.SunGraphics2D)
            return ((sun.java2d.SunGraphics2D) graphics).transform;
        return graphics.getTransform();
    }

    static double pixelScale(Graphics2D graphics) {
        return deviceTransform(graphics).getScaleX();
    }

    static boolean supported(Graphics2D target) {
        if (!EventQueue.isDispatchThread() || target instanceof PrinterGraphics
                || !AlphaComposite.SrcOver.equals(target.getComposite())) return false;
        AffineTransform transform = deviceTransform(target);
        double scale = transform.getScaleX();
        if ((scale != 1 && scale != 2) || transform.getScaleY() != scale
                || transform.getShearX() != 0 || transform.getShearY() != 0
                || transform.getTranslateX() != Math.rint(transform.getTranslateX())
                || transform.getTranslateY() != Math.rint(transform.getTranslateY())) return false;
        Rectangle clip = target.getClipBounds();
        if (clip == null || clip.isEmpty()
                || clip.getWidth() * clip.getHeight() * scale * scale > MAX_PIXELS) return false;
        GraphicsConfiguration config = target.getDeviceConfiguration();
        return config != null && config.getDevice().getType() == GraphicsDevice.TYPE_RASTER_SCREEN;
    }

    private static int roundUp(int pixels) {
        return ((pixels + GROWTH_STEP - 1) / GROWTH_STEP) * GROWTH_STEP;
    }

    private static BufferedImage allocate(int width, int height, BufferedImage prior) {
        int w = roundUp(width);
        int h = roundUp(height);
        if (prior != null) {
            w = Math.max(w, prior.getWidth());
            h = Math.max(h, prior.getHeight());
        }
        if ((long) w * h > MAX_PIXELS) {
            w = width;
            h = height;
        }
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        image.setAccelerationPriority(0f);
        return image;
    }

    private static void prepare(Graphics2D g, Graphics2D target, Rectangle clip, int scale) {
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, clip.width * scale, clip.height * scale);
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHints(target.getRenderingHints());
        g.setFont(target.getFont());
        g.setPaint(target.getPaint());
        g.setStroke(target.getStroke());
        g.setBackground(target.getBackground());
        g.scale(scale, scale);
        g.translate(-clip.x, -clip.y);
        g.setClip(clip);
    }

    static BufferedImage render(Graphics2D target, Consumer<Graphics2D> paint) {
        Rectangle clip = target.getClipBounds();
        int scale = (int) pixelScale(target);
        int width = scale * clip.width;
        int height = scale * clip.height;
        SoftReference<BufferedImage> cached = CACHE.get();
        BufferedImage image = cached == null ? null : cached.get();
        if (image == null || image.getWidth() < width || image.getHeight() < height) {
            image = allocate(width, height, image);
            cached = new SoftReference<>(image);
        }
        CACHE.set(null);
        GestureLayer.forget();
        Graphics2D layer = image.createGraphics();
        try {
            prepare(layer, target, clip, scale);
            paint.accept(layer);
            target.drawImage(image, clip.x, clip.y, clip.x + clip.width, clip.y + clip.height,
                    0, 0, width, height, null);
        } finally {
            layer.dispose();
            CACHE.set(cached);
            GestureLayer.forget();
        }
        return image;
    }
}
