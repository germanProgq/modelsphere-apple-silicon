def install(adapt):
    adapt("jack/graphic/Grid.java", [
        ("Rectangle snapedRect = new Rectangle(rect);", """Rectangle snapedRect = new Rectangle(rect);
        if (view.getZoomFactor() <= .25f || getHorizontalOffset() <= 0 || getVerticalOffset() <= 0)
            return snapedRect;"""),
    ])
    adapt("jack/graphic/tool/SelectTool.java", [
        ("public final void keyPressed(KeyEvent e) {", """public final void keyPressed(KeyEvent e) {
        if (inDrag && e.getKeyCode() != KeyEvent.VK_ESCAPE) return;"""),
        ("if (operation == RESHAPE_LINE)","if (operation == RESHAPE_LINE && keyMoveRect == null)"),
        ("private BufferedImage moveImage;", """private BufferedImage moveImage;
    private Rectangle snapBounds;
    private int gripX, gripY;"""),
        ("xPressed = e.getX();", """if (dragDrawn || moveImage != null) reset();
        dragRect = moveRect = snapBounds = null;
        linePolygon = null;
        gripX = gripY = 0;
        xPressed = e.getX();"""),
        (("        if (operation == MOVE) {\n            initMoveImage();",
          "    public final void mouseDragged(MouseEvent e) {"), """    }

    private Rectangle computeSelectionRect() {
        return DragPreview.bounds(model.getSelectedComponents(),false);
    }

    private void initMoveImage() {
        if (moveImage != null) moveImage.flush();
        moveImage = DragPreview.capture(view,keyMoveRect != null ? keyMoveRect : moveRect);
    }

"""),
        ("            inDrag = true;", """            if (operation == MOVE) initMoveImage();
            inDrag = true;"""),
        (("        this.getDiagramView().areaDamaged(dragRect);\n        dragDrawn = false;",
          "            if (!inMergeSituation) {"), """        updateDrag(e,true);
    }

    private void updateDrag(MouseEvent e, boolean scroll) {
        if (dragDrawn) view.areaDamaged(dragRect);
        dragDrawn = false;
        Rectangle page = model.getDrawingArea();
        boolean anchored = operation == RESIZE || (operation == RESHAPE_LINE && onPoint
            && (!onEndPoint || ((Line)clickComp).isFreeLine()));
        Point pointer = anchored ? DragPreview.anchored(e) : e.getPoint();
        xDragged = GraphicUtil.confineXToRect(pointer.x+gripX,page);
        yDragged = GraphicUtil.confineYToRect(pointer.y+gripY,page);

        if (operation == MOVE && isMergeAllowed(xDragged, yDragged)) {
"""),
        (("        if (!scrollToVisible(xDragged, yDragged)) {",
          "            reset();\n            switch (operation) {"), """        if (scroll && e.getID() == MouseEvent.MOUSE_DRAGGED) scrollToVisible(xDragged,yDragged);
        switch (operation) {
        case SELECT:
            computeSelectDrag();
            break;
        case MOVE:
            computeMoveDrag(DragPreview.anchored(e));
            break;
        case RESIZE:
            computeResizeDrag();
            break;
        case RESHAPE_LINE:
            dragRect = DragPreview.lineBounds(linePolygon,lineInd,onPoint,xDragged,yDragged);
            break;
        }
        dragDrawn = true;
        view.areaDamaged(dragRect);
    }

    public void mouseReleased(MouseEvent e) {
        if (inDrag && dragDrawn) {
            updateDrag(e,false);
"""),
        ("g.drawImage(moveImage, rect.x, rect.y, null);",
         "g.drawImage(moveImage, rect.x, rect.y, rect.width, rect.height, null);"),
        (("            if (moveRect != null)\n                view.areaDamaged(moveRect);",
          "        if (moveImage != null) {\n            moveImage.flush();"), """        }
        inDrag = false;
        linePolygon = null;
        if (inMergeSituation) {
            view.setCursor(oldCursor);
            inMergeSituation = false;
        }
"""),
        (("            moveRect = new Rectangle(clickComp.getRectangle());",
          "        case SelectTool.RESHAPE_LINE:\n            Line line = (Line) clickComp;"), """            moveRect = computeSelectionRect();
            if (moveRect == null) return false;
            snapBounds = snapToGrid(view) ? DragPreview.bounds(model.getSelectedComponents(),true) : null;
            break;

        case SelectTool.RESIZE:
            Point grip = DragPreview.grip(clickComp.getRectangle(),handle);
            gripX = grip.x-xPressed;
            gripY = grip.y-yPressed;
            break;

"""),
        ("lineInd = line.segmentAt(view, xPressed, yPressed);", """lineInd = line.segmentAt(view, xPressed, yPressed);
            if (lineInd < 0) return false;"""),
        ("                    onEndPoint = true;", """                    onEndPoint = true;
                if (!onEndPoint || line.isFreeLine()) {
                    gripX = linePolygon.xpoints[i]-xPressed;
                    gripY = linePolygon.ypoints[i]-yPressed;
                }"""),
        ("private final void computeMoveDrag()", "private final void computeMoveDrag(Point targetPoint)"),
        ("        dragRect.translate(xDragged - xPressed, yDragged - yPressed);", """        int dx = targetPoint.x - xPressed;
        int dy = targetPoint.y - yPressed;
        if (snapBounds != null && snapToGrid(view)) {
            Rectangle target = new Rectangle(snapBounds);
            target.translate(dx,dy);
            Rectangle snapped = view.getGrid().snapTo(view,target);
            dx = snapped.x - snapBounds.x;
            dy = snapped.y - snapBounds.y;
        }
        dragRect.translate(dx,dy);"""),
        ("boolean merge, int xDelta, int yDelta", "boolean previewSnapped, int xDelta, int yDelta"),
        ("if (rect != null && snapToGrid(view))", "if (!previewSnapped && rect != null && snapToGrid(view))"),
    ])
