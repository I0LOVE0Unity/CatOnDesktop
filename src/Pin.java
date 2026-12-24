import javax.swing.JFrame;
import java.awt.Point;
import java.awt.Rectangle;

// Привязка щенка к окну: помним окно и место на нём, и двигаемся вместе с ним
public class Pin {

    private final JFrame dog;
    private Object window;    // к какому окну привязан (null = ни к какому)
    private int offsetX;      // расстояние от левого края окна до щенка
    private boolean attached; // уже сидит на месте

    public Pin(JFrame dog) {
        this.dog = dog;
    }

    public boolean isPinned() {
        return window != null;
    }

    public boolean isAttached() {
        return attached;
    }

    public void unpin() {
        window = null;
        attached = false;
    }

    // Привязывает к окну, которое под лапами щенка. false = там нет окна
    public boolean pin() {
        Object found = DesktopWindows.windowAt(dog.getX() + dog.getWidth() / 2,
                dog.getY() + dog.getHeight() + 5);
        if (found == null) {
            unpin();
            return false;
        }
        window = found;
        attached = false;
        remember();
        return true;
    }

    // Запоминает, где на окне сейчас щенок
    public void remember() {
        Rectangle w = window == null ? null : DesktopWindows.bounds(window);
        if (w != null) {
            offsetX = dog.getX() - w.x;
        }
    }

    // Ставит щенка на окно. false = сейчас не на чем сидеть (открепили, свернули, закрыли)
    public boolean follow(Integer walkTo, int speed, Rectangle screen) {
        if (window == null) {
            return false;
        }
        if (!DesktopWindows.exists(window)) {
            unpin(); // окно закрыли: щенок упадёт
            return false;
        }
        Rectangle w = DesktopWindows.bounds(window);
        if (w == null) {
            attached = false; // свернули: подождёт внизу и вернётся
            return false;
        }

        if (walkTo != null && attached) {
            int step = walkTo - w.x - offsetX;
            offsetX += Math.max(-speed, Math.min(speed, step));
        }
        // Не даём щенку уйти за края окна
        offsetX = Math.max(-dog.getWidth() / 3, Math.min(offsetX, w.width - dog.getWidth() * 2 / 3));

        int x = Math.max(screen.x, Math.min(w.x + offsetX, screen.x + screen.width - dog.getWidth()));
        // У развёрнутого окна сверху нет места: сидим на его заголовке
        int y = Math.max(screen.y, w.y - dog.getHeight());

        Point now = dog.getLocation();
        if (!attached && now.distance(x, y) > 30) {
            // Возвращается на окно не телепортом, а быстрым прыжком
            double k = 25 / now.distance(x, y);
            dog.setLocation((int) (now.x + (x - now.x) * k), (int) (now.y + (y - now.y) * k));
        } else {
            attached = true;
            dog.setLocation(x, y);
        }
        return true;
    }
}
