package org.modelsphere.jack.graphic;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

public final class SurfaceTest {
    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void checkPixels(BufferedImage image, Rectangle bounds, Color inside, Color outside) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                Color expected = bounds.contains(x, y) ? inside : outside;
                require(image.getRGB(x, y) == expected.getRGB(), "Incorrect pixel at " + x + ", " + y);
            }
        }
    }

    private static void partialRepaint(int scale) {
        BufferedImage image = new BufferedImage(64 * scale, 32 * scale, BufferedImage.TYPE_INT_RGB);
        Graphics2D target = image.createGraphics();
        try {
            target.scale(scale, scale);
            target.translate(-13, -19);
            target.setClip(13, 19, 64, 32);
            require(FrameBuffer.pixelScale(target) == scale, "Wrong backing scale");
            require(!FrameBuffer.supported(target), "Offscreen export should paint directly");
            FrameBuffer.render(target, g -> {
                g.setColor(Color.BLUE);
                g.fillRect(13, 19, 64, 32);
            });
            Rectangle clip = new Rectangle(21, 28, 31, 17);
            target.setClip(clip);
            target.setColor(Color.WHITE);
            target.fill(clip);
            AffineTransform original = target.getTransform();
            FrameBuffer.render(target, g -> {
                require(g.getClipBounds().equals(clip), "Incorrect dirty rectangle");
                require(g.getColor().equals(Color.WHITE), "Lost paint state");
                RetinaCanvas.configure(g);
                require(g.getRenderingHint(RenderingHints.KEY_STROKE_CONTROL)
                        == RenderingHints.VALUE_STROKE_PURE, "Strokes lost subpixel precision");
                g.setColor(Color.RED);
                g.fillRect(21, 28, 1, 1);
            });
            require(target.getTransform().equals(original) && target.getClipBounds().equals(clip)
                    && target.getColor().equals(Color.WHITE), "Graphics state leaked");
            require(image.getRGB(8 * scale, 9 * scale) == Color.RED.getRGB(), "Wrong clip origin");
            target.fillRect(21, 28, 1, 1);
            checkPixels(image, new Rectangle(8 * scale, 9 * scale, 31 * scale, 17 * scale),
                    Color.WHITE, Color.BLUE);
        } finally {
            target.dispose();
        }
    }

    private static void nestedPaint() {
        BufferedImage outer = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        BufferedImage inner = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D first = outer.createGraphics();
        Graphics2D second = inner.createGraphics();
        Rectangle clip = new Rectangle(0, 0, 20, 20);
        try {
            first.setClip(clip);
            second.setClip(clip);
            FrameBuffer.render(first, g -> {
                g.setColor(Color.RED);
                g.fill(clip);
                FrameBuffer.render(second, nested -> {
                    nested.setColor(Color.GREEN);
                    nested.fill(clip);
                });
            });
            checkPixels(inner, clip, Color.GREEN, Color.BLACK);
            checkPixels(outer, clip, Color.RED, Color.BLACK);
        } finally {
            first.dispose();
            second.dispose();
        }
    }

    private static void previewWindow() {
        Rectangle page = new Rectangle(0, 0, 72000, 50000);
        Rectangle visible = new Rectangle(48000, 32000, 1140, 800);
        Rectangle region = GestureLayer.captureBounds(page, visible);
        require(page.contains(region) && region.contains(visible), "Preview clips visible graphics");
        require(region.width <= visible.width * 2 && region.height <= visible.height * 2,
                "Zoomed page triggered a full-page capture");
        require(region.contains(new Rectangle(47994, 31995, 1140, 800)), "No room for small pans");
        require(GestureLayer.covers(region, new Rectangle(57600, 38400, 1140, 800), 1.2),
                "A zoom inside a cached region forced another capture");
        require(!GestureLayer.covers(region, new Rectangle(57700, 40500, 1140, 800), 1.2),
                "A zoom outside a cached region left a blank strip");
        require(!GestureLayer.covers(region, new Rectangle(47000, 32000, 1140, 800), 1),
                "A pan exposed stale preview pixels");
        Rectangle edge = new Rectangle(70860, 49200, 1140, 800);
        Rectangle atEdge = GestureLayer.captureBounds(page, edge);
        require(page.contains(atEdge) && atEdge.contains(edge), "Preview exceeded page bounds");
        require(GestureLayer.captureBounds(visible, visible).equals(visible), "Small page was clipped");
    }

    private static void projectedPixels(int scale) {
        BufferedImage canvas = new BufferedImage(60 * scale, 48 * scale, BufferedImage.TYPE_INT_RGB);
        BufferedImage cache = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB_PRE);
        Rectangle source = new Rectangle(80, 120, 32, 24);
        Graphics2D pixels = cache.createGraphics();
        Graphics2D target = canvas.createGraphics();
        try {
            pixels.setColor(Color.RED);
            pixels.fillRect(0, 0, 128, 128);
            pixels.setColor(Color.BLUE);
            pixels.fillRect(0, 0, source.width * scale, source.height * scale);
            target.scale(scale, scale);
            target.translate(-92, -144);
            target.setClip(92, 144, 60, 48);
            AffineTransform original = target.getTransform();
            GestureLayer.project(target, cache, source, scale, 1.25);
            require(target.getTransform().equals(original), "Projection changed the tool coordinates");
            checkPixels(canvas, new Rectangle(8 * scale, 6 * scale, 40 * scale, 30 * scale),
                    Color.BLUE, Color.BLACK);
        } finally {
            pixels.dispose();
            target.dispose();
        }
    }

    public static void main(String[] args) {
        partialRepaint(1);
        partialRepaint(2);
        nestedPaint();
        previewWindow();
        projectedPixels(1);
        projectedPixels(2);
        System.out.println("PASS 1x and 2x dirty rectangles, surface reuse, nested paints and clipped zoom previews");
    }
}
