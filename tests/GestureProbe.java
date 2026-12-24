package org.modelsphere.jack.graphic;

public final class GestureProbe {
    public static void zoom(DiagramView view, float factor) { MacViewport.applyZoom(view,factor,true); }
    public static void stop(DiagramView view) { GestureLayer.invalidate(view); }
}
