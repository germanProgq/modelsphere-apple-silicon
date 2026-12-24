import java.awt.*;
import org.modelsphere.jack.graphic.ViewportMath;

public final class ViewportTest {
    private static void require(boolean result) {
        if (!result) throw new AssertionError();
    }

    private static void preciseMotion() {
        Dimension extent = new Dimension(640,480);
        Dimension content = new Dimension(20000,15000);
        Point origin = new Point(2500,2000);
        Point cursor = new Point(374,191);
        ViewportMath.Motion motion = new ViewportMath.Motion(origin,1);
        for (int i = 0; i < 1000; i++)
            motion = motion.zoom(.0001,cursor);
        Point expected = ViewportMath.anchor(origin,cursor,1,Math.exp(.1),content,extent);
        require(motion.position().equals(expected));
        for (int i = 0; i < 1000; i++)
            motion = motion.zoom(-.0001,cursor);
        require(motion.position().equals(origin));
        require(motion.zoom(1000,cursor).scale == 10);
        require(motion.zoom(-1000,cursor).scale == .01);
        require(motion.zoom(Double.NaN,cursor) == motion);
        ViewportMath.Motion first = new ViewportMath.Motion(new Point(),1);
        ViewportMath.Motion enlarged = first.zoom(Math.log(1.1),new Point(620,100));
        require(enlarged.pan(0,0,new Dimension(852,649),new Dimension(785,585))
            .position().equals(new Point(62,10)));
        require(motion.pan(-1e5,1e5,content,extent).position().equals(new Point(0,14520)));
    }

    public static void main(String[] args) {
        preciseMotion();
        for (int width : new int[]{370, 800, 1190, 1536, 3440}) {
            for (int height : new int[]{260, 680, 960, 1930}) {
                for (double factor : new double[]{.25, 1, 1.5, 4}) {
                    Dimension pane = new Dimension(width,height);
                    Rectangle page = new Rectangle(0,0,1800,1200);
                    double scale = ViewportMath.fit(page,pane);
                    require(scale > 0 && page.width*scale <= width && page.height*scale <= height);
                    Point at = new Point(width/3,height/2);
                    Point pos = new Point(width,height);
                    Point result = ViewportMath.anchor(pos,at,factor,2*factor,
                        new Dimension(40000,40000),pane);
                    require(result.x+at.x == 2*(pos.x+at.x));
                    require(result.y+at.y == 2*(pos.y+at.y));
                    require(ViewportMath.anchor(pos,at,1,0.1,new Dimension(50,50),pane).equals(new Point()));
                }
            }
        }
        require(ViewportMath.clamp(100)==10);
        require(ViewportMath.clamp(-1)>0);
        require(ViewportMath.clamp(Double.NaN)==1);
        System.out.println("PASS fit, clipping, scale boundaries and pointer anchor");
    }
}
