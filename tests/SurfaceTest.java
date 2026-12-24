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

    public static void main(String[] args) {
        partialRepaint(1);
        partialRepaint(2);
        nestedPaint();
        System.out.println("PASS 1x and 2x dirty rectangles, clean surface reuse, nested painting");
    }
}
