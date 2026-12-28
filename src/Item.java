import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.function.IntBinaryOperator;

// Предмет в отдельном окне (миска, мяч): перетаскивается, без опоры падает
public class Item {

    public final String animation; // какую анимацию включает: "eat" или "play"
    public final int xInFrame;     // где предмет нарисован в кадре (щенок смотрит влево)
    public final int width;
    public final int height;
    public long left = 0;          // сколько миллисекунд осталось есть или играть

    private final JFrame frame = new JFrame();
    private boolean dragging = false;
    private int fallSpeed = 0;

    // Для мяча: точное положение, скорость (пикселей за тик) и путь мышки перед броском
    private static final double MAX_THROW = 35;
    private double x, y, vx, vy;
    private final ArrayDeque<long[]> trail = new ArrayDeque<>(); // время, x, y

    // Где предмет нарисован в кадре, когда щенок смотрит влево
    public static final int BOWL_X = 20;
    public static final int BALL_X = 18;

    public static Item bowl() {
        return new Item("eat", BOWL_X, read("dog/bowl.png"));
    }

    public static Item ball() {
        return new Item("play", BALL_X, read("dog/ball.png"));
    }

    private Item(String animation, int xInFrame, BufferedImage image) {
        this.animation = animation;
        this.xInFrame = xInFrame;
        this.width = image.getWidth();
        this.height = image.getHeight();
        frame.setUndecorated(true);
        frame.setBackground(new Color(0, 0, 0, 0));
        frame.setAlwaysOnTop(true);
        frame.setType(Window.Type.UTILITY); // без значка на панели задач

        JLabel label = new JLabel(new ImageIcon(image));
        frame.setContentPane(label);

        MouseAdapter mouse = new MouseAdapter() {
            private Point start;

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    hide(); // двойной клик убирает предмет
                    return;
                }
                start = e.getPoint();
                dragging = true;
                fallSpeed = 0;
                vx = 0;
                vy = 0;
                trail.clear();
                track();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                track();
                throwByTrail();
                dragging = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                frame.setLocation(e.getXOnScreen() - start.x, e.getYOnScreen() - start.y);
                track();
            }
        };
        label.addMouseListener(mouse);
        label.addMouseMotionListener(mouse);
        frame.pack();
    }

    public void show(int x, int y) {
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        x = Math.max(screen.x, Math.min(x, screen.x + screen.width - width));
        dragging = false;
        fallSpeed = 0;
        frame.setLocation(x, y);
        this.x = x;
        this.y = y;
        vx = 0;
        vy = 0;
        frame.setVisible(true);
    }

    public void hide() {
        dragging = false;
        frame.setVisible(false);
    }

    // Падает, пока не долетит до опоры (ground)
    public void fall(int ground, int gravity) {
        int bottom = frame.getY() + height;
        if (bottom < ground) {
            fallSpeed += gravity;
            frame.setLocation(frame.getX(), Math.min(bottom + fallSpeed, ground) - height);
        } else {
            fallSpeed = 0;
            frame.setLocation(frame.getX(), ground - height);
        }
    }

    // Запоминает положение за последние 100 мс: по нему считается сила броска
    private void track() {
        long now = System.currentTimeMillis();
        trail.add(new long[]{now, frame.getX(), frame.getY()});
        while (now - trail.peekFirst()[0] > 100) {
            trail.pollFirst();
        }
    }

    private void throwByTrail() {
        x = frame.getX();
        y = frame.getY();
        long[] first = trail.peekFirst();
        long[] last = trail.peekLast();
        double ticks = Math.max(1, (last[0] - first[0]) / 16.0);
        vx = Math.max(-MAX_THROW, Math.min((last[1] - first[1]) / ticks, MAX_THROW));
        vy = Math.max(-MAX_THROW, Math.min((last[2] - first[2]) / ticks, MAX_THROW));
    }

    // Полёт мяча с отскоками. ground получает центр и низ мяча и отдаёт высоту опоры
    public void bounce(IntBinaryOperator ground, int gravity, Rectangle screen) {
        int floor = ground.applyAsInt((int) Math.round(x) + width / 2, (int) Math.round(y) + height);
        vy += gravity;
        x += vx;
        y += vy;

        // Края экрана
        if (x < screen.x) {
            x = screen.x;
            vx = Math.abs(vx) * 0.8;
        } else if (x > screen.x + screen.width - width) {
            x = screen.x + screen.width - width;
            vx = -Math.abs(vx) * 0.8;
        }
        if (y < screen.y) {
            y = screen.y;
            vy = Math.abs(vy) * 0.8;
        }

        // Пол или верх окна
        if (y + height >= floor) {
            y = floor - height;
            if (vy > 3) {
                vy = -vy * 0.7;
                vx *= 0.9;
            } else {
                vy = 0;
                vx = Math.abs(vx) < 0.3 ? 0 : vx * 0.97; // катится и останавливается
            }
        }
        frame.setLocation((int) Math.round(x), (int) Math.round(y));
    }

    // Уже почти не движется: щенок может взять
    public boolean isSlow() {
        return Math.abs(vx) < 3 && Math.abs(vy) < 3;
    }

    // Лежит на месте
    public boolean isStill() {
        return vy == 0 && Math.abs(vx) < 1;
    }

    public boolean isVisible() {
        return frame.isVisible();
    }

    public boolean isDragging() {
        return dragging;
    }

    public Rectangle getBounds() {
        return frame.getBounds();
    }

    private static BufferedImage read(String path) {
        return Res.read(path);
    }
}