package org.modelsphere.jack.graphic;

import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

public final class DragTest {
    private static void check(boolean state) {
        if (!state) throw new AssertionError("Unexpected drag geometry");
    }

    public static void main(String[] args) {
        for (int press = 0; press < 100; press++) {
            for (float factor : new float[]{.01f,.47f,.73f,1,1.5f,2,10}) {
                for (int d=-50; d<=50; d++) {
                    int actual = DragPreview.coordinate(press,press+d,factor)-(int)(press/factor);
                    check(actual == Math.round(d/factor));
                }
            }
        }
        Polygon route = new Polygon(new int[]{32,112,200}, new int[]{48,68,90},3);
        check(DragPreview.lineBounds(route,1,true,105,24).equals(new Rectangle(32,24,168,66)));
        check(DragPreview.lineBounds(route,0,true,93,8).equals(new Rectangle(93,8,19,60)));
        check(DragPreview.lineBounds(route,1,false,202,16).equals(new Rectangle(112,16,90,74)));
        check(DragPreview.lineBounds(route,2,true,185,83).equals(new Rectangle(112,68,73,15)));
        Rectangle box = new Rectangle(10,12,50,26);
        for (int edge=0; edge<=5; edge++) {
            Point grip = DragPreview.grip(box,edge);
            check(grip.x == (edge<3 ? 10:60));
            check(grip.y == 12+(edge%3)*13);
        }
        check(DragPreview.allocate(new Rectangle(10,0),1)==null);
        check(DragPreview.allocate(new Rectangle(Integer.MAX_VALUE,Integer.MAX_VALUE),2)==null);
        check(DragPreview.allocate(new Rectangle(10000,12000),1)==null);
        BufferedImage image = DragPreview.allocate(box,2);
        check(image.getWidth()==100 && image.getHeight()==52);
        System.out.println("PASS drag offsets, resize grips, connector damage and bounded Retina previews");
    }
}
