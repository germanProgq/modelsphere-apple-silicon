package org.modelsphere.jack.graphic;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;

public final class ViewportMath {
    private static final double MIN_SCALE = .01;
    private static final double MAX_SCALE = 10;

    private ViewportMath() {}

    public static double clamp(double scale) {
        return Double.isFinite(scale) ? Math.max(MIN_SCALE, Math.min(MAX_SCALE,scale)) : 1;
    }

    public static double fit(Rectangle bounds, Dimension extent) {
        double width = Math.max(1,extent.width - 2);
        double height = Math.max(1,extent.height - 2);
        return Math.min(1, clamp(Math.min(width / Math.max(1,bounds.width),
                                         height / Math.max(1,bounds.height))));
    }

    public static Point anchor(Point offset, Point cursor, double oldScale, double newScale,
                               Dimension content, Dimension extent) {
        return new Motion(offset,oldScale).at(newScale,cursor).pan(0,0,content,extent).position();
    }

    public static final class Motion {
        public final double scale;
        private final double x;
        private final double y;

        public Motion(Point offset, double scale) {
            this(offset.x,offset.y,scale);
        }

        private Motion(double x, double y, double scale) {
            this.x = x;
            this.y = y;
            this.scale = scale;
        }

        public Point position() {
            return new Point((int)Math.round(x),(int)Math.round(y));
        }

        public Motion zoom(double delta, Point cursor) {
            if (!Double.isFinite(delta) || delta == 0) return this;
            return at(clamp(Math.min(MAX_SCALE,scale * Math.exp(delta))),cursor);
        }

        private Motion at(double next, Point cursor) {
            double ratio = next / scale;
            return new Motion((x + cursor.x) * ratio - cursor.x,
                              (y + cursor.y) * ratio - cursor.y,next);
        }

        public Motion pan(double dx, double dy, Dimension content, Dimension extent) {
            return new Motion(axis(x+dx,content.width-extent.width),
                              axis(y+dy,content.height-extent.height),scale);
        }

        private static double axis(double value, int limit) {
            return Math.max(0, Math.min(limit,value));
        }
    }
}
