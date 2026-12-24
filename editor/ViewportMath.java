package org.modelsphere.jack.graphic;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;

public final class ViewportMath {
    private ViewportMath() {}

    public static double clamp(double scale) {
        return Double.isFinite(scale) ? Math.max(.02, Math.min(10,scale)) : 1;
    }

    public static double fit(Rectangle bounds, Dimension extent) {
        double width = Math.max(1,extent.width - 2);
        double height = Math.max(1,extent.height - 2);
        return Math.min(1, clamp(Math.min(width / Math.max(1,bounds.width),
                                         height / Math.max(1,bounds.height))));
    }

    public static Point anchor(Point offset, Point cursor, double oldScale, double newScale,
                               Dimension content, Dimension extent) {
        double ratio = newScale / oldScale;
        return new Point(axis(offset.x,cursor.x,ratio,content.width-extent.width),
                         axis(offset.y,cursor.y,ratio,content.height-extent.height));
    }

    private static int axis(int origin,int at,double ratio,int limit) {
        long location = Math.round((origin + (double)at) * ratio - at);
        return (int)Math.max(0,Math.min(limit,location));
    }
}
