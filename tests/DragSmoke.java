import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.KeyEvent;
import java.util.Enumeration;
import javax.swing.JViewport;
import org.modelsphere.jack.baseDb.db.Db;
import org.modelsphere.jack.graphic.DiagramView;
import org.modelsphere.jack.graphic.GraphicComponent;
import org.modelsphere.jack.graphic.GraphicNode;
import org.modelsphere.jack.graphic.Line;
import org.modelsphere.jack.graphic.MacViewport;
import org.modelsphere.jack.srtool.graphic.ApplicationDiagram;
import org.modelsphere.sms.db.DbSMSFreeLineGo;
import org.modelsphere.sms.db.DbSMSFreeFormGo;
import org.modelsphere.sms.db.srtypes.SMSFreeForm;

final class DragSmoke {
    private final DiagramView view;
    private final Db db;
    private final JViewport pane;

    private DragSmoke(DiagramView view, Db db) {
        this.view = view;
        this.db = db;
        pane = (JViewport)view.getParent();
    }

    static void run(DiagramView view, Db db) throws Exception {
        DragSmoke test = new DragSmoke(view,db);
        for (float factor : new float[] {0.73f,1f,1.65f}) {
            view.setZoomFactor(factor);
            test.moveBox();
            test.moveBend();
            if (factor == 1f) {
                test.freeLine();
                test.shapes();
            }
        }
        view.getModel().deselectAll();
        MacViewport.refit(view);
    }

    private void center(Point point) {
        int x = Math.min(point.x-pane.getWidth()/2,view.getWidth()-pane.getWidth());
        int y = Math.min(point.y-pane.getHeight()/2,view.getHeight()-pane.getHeight());
        pane.setViewPosition(new Point(Math.max(0,x),Math.max(0,y)));
    }

    private Point pixel(int x, int y) {
        return new Point(Math.round(x*view.getZoomFactor()),Math.round(y*view.getZoomFactor()));
    }

    private Point model(Point p) {
        return new Point((int)(p.x/view.getZoomFactor()),(int)(p.y/view.getZoomFactor()));
    }

    private boolean hit(GraphicComponent component, Point press) {
        Point p = model(press);
        return view.getModel().graphicAt(view,p.x,p.y,-1,true) == component;
    }

    private void moveBox() throws Exception {
        view.getModel().deselectAll();
        Enumeration<?> items = view.getModel().components();
        while (items.hasMoreElements()) {
            Object item = items.nextElement();
            if (!(item instanceof GraphicNode)) continue;
            GraphicComponent box = (GraphicComponent)item;
            Rectangle original = new Rectangle(box.getRectangle());
            Point press = pixel(original.x+original.width/2,original.y+original.height/3);
            Point shift = delta();
            Rectangle expected = new Rectangle(original);
            expected.translate(shift.x,shift.y);
            if (!view.getModel().getDrawingArea().contains(expected) || !hit(box,press)) continue;
            center(press);
            drag(press);
            require(expected.equals(box.getRectangle()), "Box drop at "+view.getZoomFactor()+
                " expected "+expected+" got "+box.getRectangle());
            db.undo();
            require(original.equals(box.getRectangle()),"Undo box drag");
            db.redo();
            require(expected.equals(box.getRectangle()),"Redo box drag");
            db.undo();
            cancel(press);
            require(original.equals(box.getRectangle()),"Escape moved the box");
            if (view.getZoomFactor() == 1f) {
                keyboard(box,original);
                flick(press,box,original,expected);
            }
            if (view.getZoomFactor() == 1.65f) {
                scroll(press,box,original);
                afterZoom(press,box,original);
            }
            System.out.println("PASS box drag, cancel, undo, redo and pixel cleanup at "+view.getZoomFactor());
            return;
        }
        throw new AssertionError("No draggable node in test diagram");
    }

    private void flick(Point press, GraphicComponent box, Rectangle original, Rectangle expected) throws Exception {
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        event(MouseEvent.MOUSE_DRAGGED,press,2,1);
        event(MouseEvent.MOUSE_RELEASED,press,29,21);
        require(expected.equals(box.getRectangle()),"Coalesced drag lost the final position");
        db.undo();
        require(original.equals(box.getRectangle()),"Undo quick drag");
        System.out.println("PASS coalesced mouse release");
    }

    private void scroll(Point press, GraphicComponent box, Rectangle original) throws Exception {
        int offset = press.x-5;
        if (offset < 30 || offset+pane.getWidth() >= view.getWidth() || original.x < 35) return;
        pane.setViewPosition(new Point(offset,pane.getViewPosition().y));
        view.getModel().deselectAll();
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        pane.setViewPosition(new Point(offset-20,pane.getViewPosition().y));
        event(MouseEvent.MOUSE_RELEASED,press,-20,0);
        require(original.equals(box.getRectangle()),"Scroll without pointer movement dragged a box");
        pane.setViewPosition(new Point(offset,pane.getViewPosition().y));
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        event(MouseEvent.MOUSE_DRAGGED,press,-26,0);
        require(pane.getViewPosition().x < offset,"Drag did not scroll at left edge");
        event(MouseEvent.MOUSE_RELEASED,press,-28,0);
        Rectangle expected = new Rectangle(original);
        expected.translate(Math.round(-28/view.getZoomFactor()),0);
        require(expected.equals(box.getRectangle()),"Drop lost during autoscroll");
        db.undo();
        center(press);
        System.out.println("PASS stationary pointer during scroll and edge drop");
    }

    private void afterZoom(Point press, GraphicComponent box, Rectangle original) throws Exception {
        Point before = pane.getViewPosition();
        float zoom = view.getZoomFactor();
        view.dispatchEvent(new MouseWheelEvent(view,MouseWheelEvent.MOUSE_WHEEL,System.currentTimeMillis(),
            InputEvent.CTRL_DOWN_MASK,press.x,press.y,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,1,-1));
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        float next = view.getZoomFactor();
        require(next > zoom,"Press did not settle pending zoom");
        Point origin = new Point(press);
        Point after = pane.getViewPosition();
        origin.translate(after.x-before.x,after.y-before.y);
        event(MouseEvent.MOUSE_DRAGGED,origin,14,12);
        view.keyPressed(new KeyEvent(view,KeyEvent.KEY_PRESSED,System.currentTimeMillis(),
            InputEvent.SHIFT_DOWN_MASK,KeyEvent.VK_RIGHT,KeyEvent.CHAR_UNDEFINED));
        view.keyReleased(new KeyEvent(view,KeyEvent.KEY_RELEASED,System.currentTimeMillis(),
            InputEvent.SHIFT_DOWN_MASK,KeyEvent.VK_RIGHT,KeyEvent.CHAR_UNDEFINED));
        MacViewport.refit(view);
        view.setZoomFactor(1f);
        require(next == view.getZoomFactor(),"Zoom changed mid-drag");
        event(MouseEvent.MOUSE_RELEASED,origin,29,21);
        Point shift = delta();
        Rectangle expected = new Rectangle(original);
        expected.translate(shift.x,shift.y);
        require(expected.equals(box.getRectangle()),"Drag after zoom missed the target");
        db.undo();
        view.setZoomFactor(zoom);
        System.out.println("PASS immediate drag after zoom and zoom lock during drag");
    }

    private DbSMSFreeFormGo rectangle(Rectangle bounds) throws Exception {
        DbSMSFreeFormGo item = new DbSMSFreeFormGo(((ApplicationDiagram)view.getModel()).getDiagramGO(),
            SMSFreeForm.getInstance(SMSFreeForm.RECTANGLE));
        item.setRectangle(bounds);
        return item;
    }

    private void shapes() throws Exception {
        view.getModel().deselectAll();
        db.beginWriteTrans("Temporary shapes for resize and group movement");
        Rectangle left = new Rectangle(30,20,82,38);
        Rectangle right = new Rectangle(174,20,68,38);
        DbSMSFreeFormGo one = rectangle(left);
        DbSMSFreeFormGo two = rectangle(right);
        db.commitTrans();
        GraphicComponent first = (GraphicComponent)one.getGraphicPeer();
        GraphicComponent second = (GraphicComponent)two.getGraphicPeer();
        first.setSelected(true);
        Point corner = new Point(left.x+left.width+2,left.y+left.height+2);
        center(corner);
        drag(corner);
        Rectangle size = new Rectangle(left.x,left.y,left.width+29,left.height+21);
        require(size.equals(first.getRectangle()),"Resize grip slipped "+first.getRectangle());
        db.undo();
        require(left.equals(first.getRectangle()),"Resize undo failed");
        first.setSelected(true);
        second.setSelected(true);
        drag(new Point(left.x+left.width/2,left.y));
        require(first.getRectangle().equals(new Rectangle(left.x+29,left.y+21,left.width,left.height)),
            "First shape in drag group");
        require(second.getRectangle().equals(new Rectangle(right.x+29,right.y+21,right.width,right.height)),
            "Second shape in drag group");
        db.undo();
        require(left.equals(first.getRectangle()) && right.equals(second.getRectangle()),"Undo group drag");
        db.undo();
        System.out.println("PASS off-center resize grip and grouped drag with undo");
    }

    private void freeLine() throws Exception {
        view.getModel().deselectAll();
        db.beginWriteTrans("Insert temporary test line");
        DbSMSFreeLineGo item = new DbSMSFreeLineGo(((ApplicationDiagram)view.getModel()).getDiagramGO());
        item.setPolyline(new Polygon(new int[]{30,110,110},new int[]{26,26,55},3));
        db.commitTrans();
        Line line = (Line)item.getGraphicPeer();
        require(line != null,"Missing temporary line");
        Point press = new Point(72,26);
        center(press);
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        event(MouseEvent.MOUSE_RELEASED,press,0,0);
        require(line.isSelected(),"Temporary line not selected");
        DragOverlay overlay = new DragOverlay(view);
        overlay.step(() -> view.keyPressed(new KeyEvent(view,KeyEvent.KEY_PRESSED,System.currentTimeMillis(),
            InputEvent.SHIFT_DOWN_MASK,KeyEvent.VK_RIGHT,KeyEvent.CHAR_UNDEFINED)),true);
        overlay.step(() -> view.keyReleased(new KeyEvent(view,KeyEvent.KEY_RELEASED,System.currentTimeMillis(),
            InputEvent.SHIFT_DOWN_MASK,KeyEvent.VK_RIGHT,KeyEvent.CHAR_UNDEFINED)),false);
        require(hasPoint(line.getPoly(),new Point(111,26)),"Free line nudge failed");
        db.undo();
        db.undo();
        System.out.println("PASS free connector keyboard preview, nudge and undo");
    }

    private void moveBend() throws Exception {
        view.getModel().deselectAll();
        Enumeration<?> items = view.getModel().components();
        while (items.hasMoreElements()) {
            Object item = items.nextElement();
            if (!(item instanceof Line)) continue;
            Line line = (Line)item;
            Polygon p = line.getPoly();
            for (int i=1; i<p.npoints-1; i++) {
                Point press = pixel(p.xpoints[i],p.ypoints[i]);
                press.translate(1,1);
                Point m = model(press);
                if (!hit(line,press) || line.pointAt(view,m.x,m.y,line.segmentAt(view,m.x,m.y)) != i) continue;
                Point original = new Point(p.xpoints[i],p.ypoints[i]);
                Point expected = delta();
                expected.translate(original.x,original.y);
                if (!view.getModel().getDrawingArea().contains(expected)) continue;
                center(press);
                drag(press);
                require(hasPoint(line.getPoly(),expected),"Missing bend at "+expected+" zoom "+view.getZoomFactor());
                db.undo();
                require(hasPoint(line.getPoly(),original),"Undo bend drag");
                System.out.println("PASS connector drag and undo at "+view.getZoomFactor());
                return;
            }
        }
        System.out.println("Skipped bend test, fixture lacks a reachable bend");
    }

    private static boolean hasPoint(Polygon p, Point target) {
        for (int i=1; i<p.npoints-1; i++)
            if (target.equals(new Point(p.xpoints[i],p.ypoints[i]))) return true;
        return false;
    }

    private Point delta() {
        return new Point(Math.round(29/view.getZoomFactor()),Math.round(21/view.getZoomFactor()));
    }

    private void drag(Point press) {
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        DragOverlay preview = new DragOverlay(view);
        preview.step(() -> event(MouseEvent.MOUSE_DRAGGED,press,12,13),true);
        preview.step(() -> event(MouseEvent.MOUSE_DRAGGED,press,21,18),true);
        preview.step(() -> event(MouseEvent.MOUSE_RELEASED,press,29,21),false);
    }

    private void cancel(Point press) {
        event(MouseEvent.MOUSE_PRESSED,press,0,0);
        DragOverlay preview = new DragOverlay(view);
        preview.step(() -> event(MouseEvent.MOUSE_DRAGGED,press,12,13),true);
        preview.step(() -> view.keyPressed(new KeyEvent(view,KeyEvent.KEY_PRESSED,
            System.currentTimeMillis(),0,KeyEvent.VK_ESCAPE,KeyEvent.CHAR_UNDEFINED)),false);
        event(MouseEvent.MOUSE_RELEASED,press,29,21);
    }

    private void keyboard(GraphicComponent box, Rectangle original) throws Exception {
        int modifier = InputEvent.SHIFT_DOWN_MASK;
        view.keyPressed(new KeyEvent(view,KeyEvent.KEY_PRESSED,System.currentTimeMillis(),
            modifier,KeyEvent.VK_RIGHT,KeyEvent.CHAR_UNDEFINED));
        view.keyReleased(new KeyEvent(view,KeyEvent.KEY_RELEASED,System.currentTimeMillis(),
            modifier,KeyEvent.VK_RIGHT,KeyEvent.CHAR_UNDEFINED));
        view.keyReleased(new KeyEvent(view,KeyEvent.KEY_RELEASED,System.currentTimeMillis(),
            0,KeyEvent.VK_SHIFT,KeyEvent.CHAR_UNDEFINED));
        Rectangle expected = new Rectangle(original);
        expected.translate(1,0);
        require(expected.equals(box.getRectangle()),"Shift-arrow nudge");
        db.undo();
        require(original.equals(box.getRectangle()),"Undo keyboard nudge");
        System.out.println("PASS keyboard nudge and undo");
    }

    private void event(int id, Point press, int dx, int dy) {
        int mods = id == MouseEvent.MOUSE_RELEASED ? 0 : InputEvent.BUTTON1_DOWN_MASK;
        int button = id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        view.dispatchEvent(new MouseEvent(view,id,System.currentTimeMillis(),mods,
            press.x+dx,press.y+dy,1,false,button));
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
