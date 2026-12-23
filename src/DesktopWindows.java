import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

// Спрашивает у Windows, где сейчас находятся открытые окна
public class DesktopWindows {

    // Нужно, чтобы отсеять "невидимые видимые" окна Windows
    private interface Dwm extends StdCallLibrary {
        Dwm INSTANCE = Native.load("dwmapi", Dwm.class);
        int DwmGetWindowAttribute(HWND window, int attribute, IntByReference value, int size);
    }

    private static final int DWMWA_CLOAKED = 14;

    // Список идёт сверху вниз: первым то окно, что ближе всего к нам
    public static List<Rectangle> find() {
        List<Rectangle> result = new ArrayList<>();
        // Масштаб экрана (125%, 150%): Windows считает в других пикселях, чем Java
        double scale = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration()
                .getDefaultTransform().getScaleX();

        User32.INSTANCE.EnumWindows((window, data) -> {
            IntByReference cloaked = new IntByReference();
            Dwm.INSTANCE.DwmGetWindowAttribute(window, DWMWA_CLOAKED, cloaked, 4);

            if (User32.INSTANCE.IsWindowVisible(window)
                    && User32.INSTANCE.GetWindowTextLength(window) > 0 // у питомца заголовка нет
                    && cloaked.getValue() == 0) {
                RECT r = new RECT();
                User32.INSTANCE.GetWindowRect(window, r);
                result.add(new Rectangle(
                        (int) (r.left / scale), (int) (r.top / scale),
                        (int) ((r.right - r.left) / scale), (int) ((r.bottom - r.top) / scale)));
            }
            return true; // true = продолжать перебор
        }, null);

        return result;
    }
}
