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

    private interface Keys extends StdCallLibrary {
        Keys INSTANCE = Native.load("user32", Keys.class);
        short GetAsyncKeyState(int key);
        boolean IsWindow(HWND window);
        boolean IsIconic(HWND window); // свёрнуто ли окно
    }

    public static boolean mouseDown() {
        return isDown(0x01) || isDown(0x02); // левая или правая кнопка
    }

    public static boolean escapeDown() {
        return isDown(0x1B);
    }

    private static boolean isDown(int key) {
        return (Keys.INSTANCE.GetAsyncKeyState(key) & 0x8000) != 0;
    }

    // Самое верхнее окно в этой точке экрана (null = там только рабочий стол)
    public static Object windowAt(int x, int y) {
        Object[] found = {null};
        User32.INSTANCE.EnumWindows((window, data) -> {
            IntByReference cloaked = new IntByReference();
            Dwm.INSTANCE.DwmGetWindowAttribute(window, DWMWA_CLOAKED, cloaked, 4);
            char[] name = new char[64];
            User32.INSTANCE.GetClassName(window, name, name.length);
            Rectangle r = bounds(window);
            if (User32.INSTANCE.IsWindowVisible(window)
                    && User32.INSTANCE.GetWindowTextLength(window) > 0
                    && cloaked.getValue() == 0
                    && !Native.toString(name).equals("Progman") // это сам рабочий стол
                    && r != null && r.contains(x, y)) {
                found[0] = window;
                return false; // нашли, дальше не ищем
            }
            return true;
        }, null);
        return found[0];
    }

    // Не закрыли ли окно
    public static boolean exists(Object window) {
        HWND handle = (HWND) window;
        return Keys.INSTANCE.IsWindow(handle) && User32.INSTANCE.IsWindowVisible(handle);
    }

    // Где окно сейчас (null = свёрнуто)
    public static Rectangle bounds(Object window) {
        HWND handle = (HWND) window;
        if (Keys.INSTANCE.IsIconic(handle)) {
            return null;
        }
        double scale = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration()
                .getDefaultTransform().getScaleX();
        RECT r = new RECT();
        User32.INSTANCE.GetWindowRect(handle, r);
        return new Rectangle(
                (int) (r.left / scale), (int) (r.top / scale),
                (int) ((r.right - r.left) / scale), (int) ((r.bottom - r.top) / scale));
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