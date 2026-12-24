package org.modelsphere.jack.graphic;

import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class DragPreview {
    private static final long MAX_PIXELS = 4_000_000L;

    private DragPreview() {}

    static int coordinate(int press, int current, float scale) {
        return (int)(press/scale) + Math.round((current-press)/scale);
    }

    private static final class Pointer extends MouseEvent {
        final int anchorX;
        final int anchorY;

        Pointer(DiagramView view, MouseEvent event, int x, int y, float zoom) {
            super(view,event.getID(),event.getWhen(),event.getModifiersEx(),
                (int)(event.getX()/zoom),(int)(event.getY()/zoom),event.getXOnScreen(),event.getYOnScreen(),
                event.getClickCount(),event.isPopupTrigger(),event.getButton());
            anchorX = coordinate(x,event.getX(),zoom);
            anchorY = coordinate(y,event.getY(),zoom);
        }
    }

    static MouseEvent pointer(DiagramView view, MouseEvent event, int x, int y) {
        return new Pointer(view,event,x,y,view.getZoomFactor());
    }

    public static Point anchored(MouseEvent event) {
        if (!(event instanceof Pointer)) return event.getPoint();
        Pointer pointer = (Pointer)event;
        return new Point(pointer.anchorX,pointer.anchorY);
    }

    public static Rectangle lineBounds(Polygon path, int index, boolean vertex, int x, int y) {
        Rectangle bounds = new Rectangle(x,y,0,0);
        int before = vertex ? index-1 : index;
        if (before >= 0) bounds.add(path.xpoints[before],path.ypoints[before]);
        if (index+1 < path.npoints) bounds.add(path.xpoints[index+1],path.ypoints[index+1]);
        return bounds;
    }

    public static Point grip(Rectangle box, int handle) {
        boolean left = handle == GraphicComponent.UPPER_LEFT || handle == GraphicComponent.CENTER_LEFT
            || handle == GraphicComponent.LOWER_LEFT;
        int x = left ? box.x : box.x+box.width;
        if (handle == GraphicComponent.UPPER_LEFT || handle == GraphicComponent.UPPER_RIGHT)
            return new Point(x,box.y);
        if (handle == GraphicComponent.LOWER_LEFT || handle == GraphicComponent.LOWER_RIGHT)
            return new Point(x,box.y+box.height);
        return new Point(x,box.y+box.height/2);
    }

    private static boolean movable(GraphicComponent item, int count) {
        if (item instanceof Line) {
            Line line = (Line)item;
            return line.getNode1() == null && line.getNode2() == null;
        }
        return count == 1 || !(item instanceof LineLabel || item instanceof Attachment);
    }

    public static Rectangle bounds(GraphicComponent[] items, boolean boxesOnly) {
        Rectangle result = null;
        for (GraphicComponent item : items) {
            if (!movable(item,items.length)) continue;
            if (boxesOnly && (item instanceof Line || item instanceof LineLabel || item instanceof Attachment))
                continue;
            Rectangle box = item.getRectangle();
            result = result == null ? new Rectangle(box) : result.union(box);
        }
        return result;
    }

    static BufferedImage allocate(Rectangle rect, int density) {
        if (rect.isEmpty() || (long)rect.width*rect.height > MAX_PIXELS/(density*density)) return null;
        return new BufferedImage(rect.width*density,rect.height*density,BufferedImage.TYPE_INT_ARGB_PRE);
    }

    private static boolean internal(GraphicComponent item, Set<GraphicComponent> selected) {
        if (!(item instanceof Line)) return false;
        Line line = (Line)item;
        return selected.contains(line.getNode1()) && selected.contains(line.getNode2());
    }

    public static BufferedImage capture(DiagramView view, Rectangle source) {
        GraphicsConfiguration config = view.getGraphicsConfiguration();
        int density = config != null && config.getDevice() instanceof sun.awt.CGraphicsDevice
            ? ((sun.awt.CGraphicsDevice)config.getDevice()).getScaleFactor() : 1;
        Rectangle clip = view.zoom(source);
        BufferedImage image = allocate(clip,density);
        if (image == null) return null;
        GraphicComponent[] items = view.getModel().getSelectedComponents().clone();
        Set<GraphicComponent> selected = Collections.newSetFromMap(new IdentityHashMap<>());
        Collections.addAll(selected,items);
        view.getModel().sort(items);
        Graphics2D graphics = image.createGraphics();
        try {
            GraphicUtil.configureGraphics(graphics);
            graphics.scale(density,density);
            graphics.translate(-clip.x,-clip.y);
            graphics.setClip(clip);
            DiagramView target = RetinaCanvas.configureSelection(graphics,view);
            for (GraphicComponent item : items)
                if (movable(item,items.length) || internal(item,selected))
                    item.paint(graphics,target,0,0);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
