import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import javax.swing.RepaintManager;
import org.modelsphere.jack.graphic.DiagramView;

final class DragOverlay {
    private final DiagramView view;
    private final RepaintManager manager;
    private final Rectangle area;
    private final BufferedImage partial;
    private final BufferedImage reference;

    DragOverlay(DiagramView view) {
        this.view = view;
        manager = RepaintManager.currentManager(view);
        area = view.getVisibleRect();
        partial = image();
        reference = image();
    }

    private BufferedImage image() {
        return new BufferedImage(area.width,area.height,BufferedImage.TYPE_INT_ARGB_PRE);
    }

    private void render(BufferedImage image, Rectangle clip) {
        Graphics2D g = image.createGraphics();
        try {
            g.translate(-area.x,-area.y);
            g.setClip(clip);
            g.setComposite(AlphaComposite.Clear);
            g.fill(clip);
            g.setComposite(AlphaComposite.SrcOver);
            view.getCurrentTool().paint(g);
        } finally {
            g.dispose();
        }
    }

    private static int[] pixels(BufferedImage image) {
        return ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
    }

    void step(Runnable event, boolean visible) {
        manager.markCompletelyClean(view);
        event.run();
        Rectangle dirty = manager.getDirtyRegion(view);
        if (dirty.isEmpty()) throw new AssertionError("Missing preview repaint");
        render(partial,dirty);
        render(reference,area);
        if (!Arrays.equals(pixels(partial),pixels(reference)))
            throw new AssertionError("Stale preview outside "+dirty);
        if (visible != Arrays.stream(pixels(reference)).anyMatch(pixel -> pixel != 0))
            throw new AssertionError("Unexpected preview visibility "+visible);
    }
}
