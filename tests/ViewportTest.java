import java.awt.*;
import org.modelsphere.jack.graphic.ViewportMath;

public final class ViewportTest {
    private static void require(boolean result) {
        if (!result) throw new AssertionError();
    }

    public static void main(String[] args) {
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
