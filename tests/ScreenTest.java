import java.awt.Insets;
import java.awt.Rectangle;

public final class ScreenTest {
    private static void expect(Rectangle expected, Rectangle actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    public static void main(String[] args) {
        Rectangle primary = ScreenPlacement.usable(new Rectangle(0, 0, 1728, 1117),
            new Insets(38, 0, 87, 0));
        Rectangle left = ScreenPlacement.usable(new Rectangle(-2560, -300, 2560, 1440),
            new Insets(24, 60, 0, 0));
        expect(new Rectangle(0, 38, 1728, 992), primary);
        expect(new Rectangle(-2500, -276, 2500, 1416), left);
        Rectangle first = new Rectangle(28, 50, 1672, 968);
        expect(first, ScreenPlacement.place(null, primary, left));
        expect(first, ScreenPlacement.place(new Rectangle(120, 130, 10, 40), primary));

        Rectangle saved = new Rectangle(-2440, -150, 2200, 1200);
        expect(saved, ScreenPlacement.place(saved, primary, left));
        expect(primary, ScreenPlacement.place(saved, primary));
        expect(new Rectangle(-800, 38, 800, 600),
            ScreenPlacement.place(new Rectangle(-600, 38, 800, 600), primary, left));
        expect(new Rectangle(464, 234, 800, 600),
            ScreenPlacement.place(new Rectangle(-1600, 100, 800, 600), primary));
        expect(new Rectangle(928, 38, 800, 600),
            ScreenPlacement.place(new Rectangle(1200, -5, 800, 600), primary));
        expect(new Rectangle(40, 45, 1648, 968),
            ScreenPlacement.place(new Rectangle(40, 45, 1648, 968), primary));
        expect(new Rectangle(-2440, -150, 2200, 1200), saved);
        checkSizes(primary, left);
        System.out.println("PASS screen insets, launch, saved bounds, monitor changes and resizing");
    }

    private static void checkSizes(Rectangle primary, Rectangle left) {
        for (int width : new int[] {1, 320, 1024, 1728, 4096, Integer.MAX_VALUE}) {
            for (int x : new int[] {Integer.MIN_VALUE, -2300, -100, 100, 1500, Integer.MAX_VALUE}) {
                Rectangle saved = new Rectangle(x, 10, width, 720);
                Rectangle result = ScreenPlacement.place(saved, primary, left);
                if (!primary.contains(result) && !left.contains(result)) {
                    throw new AssertionError("Outside usable area " + result);
                }
                expect(result, ScreenPlacement.place(result, primary, left));
            }
        }
    }
}
