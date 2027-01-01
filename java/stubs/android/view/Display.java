package android.view;
import android.util.DisplayMetrics;
public class Display {
    public void getMetrics(DisplayMetrics outMetrics) { outMetrics.widthPixels = 1080; outMetrics.heightPixels = 1920; outMetrics.density = 2.75f; outMetrics.densityDpi = 440; }
    public int getWidth() { return 1080; }
    public int getHeight() { return 1920; }
}
