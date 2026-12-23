import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Pet {

    private static boolean dragging = false; // держишь ли ты окно мышкой
    private static Integer targetX;          // куда идёт по горизонтали (null = стоит)
    private static int fallSpeed = 0;        // скорость по вертикали (минус = летит вверх)
    private static double jumpSpeedX = 0;    // скорость вбок во время прыжка
    private static double jumpX;             // точная координата x во время прыжка
    private static boolean inAir = false;    // в прыжке или падает
    private static List<Rectangle> windows = new ArrayList<>(); // чужие окна

    private static final int GRAVITY = 1;    // насколько быстро разгоняется падение
    private static final int WALK_SPEED = 2; // скорость ходьбы
    private static final CatAnimation cat = new CatAnimation();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Pet::createWindow);
    }

    private static void createWindow() {
        JFrame frame = new JFrame();
        frame.setUndecorated(true);                  // без рамки (обязательно до показа окна)
        frame.setBackground(new Color(0, 0, 0, 0));  // полностью прозрачный фон
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setAlwaysOnTop(true);                  // поверх других окон

        JLabel label = new JLabel(cat.next(false, false, 0));
        frame.setContentPane(label);

        // Перетаскивание мышкой и закрытие двойным кликом
        MouseAdapter mouse = new MouseAdapter() {
            private Point start;

            @Override
            public void mousePressed(MouseEvent e) {
                start = e.getPoint();
                dragging = true;   // пока держим, гравитация не действует
                targetX = null;    // прогулку отменяем
                fallSpeed = 0;
                jumpSpeedX = 0;
                if (e.getClickCount() == 2) {
                    System.exit(0);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragging = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                frame.setLocation(e.getXOnScreen() - start.x, e.getYOnScreen() - start.y);
            }
        };
        label.addMouseListener(mouse);
        label.addMouseMotionListener(mouse);

        frame.pack();                       // размер окна = размер картинки
        frame.setLocationRelativeTo(null);  // по центру экрана
        frame.setVisible(true);
        startWandering(frame, label);
    }

    private static void startWandering(JFrame frame, JLabel label) {
        Random random = new Random();

        // Пять раз в секунду обновляет список окон: их могли подвинуть или закрыть
        new Timer(200, e -> windows = DesktopWindows.find()).start();

        // Раз в 2 секунды решает: прогуляться, прыгнуть на окно или постоять
        new Timer(2000, e -> {
            if (dragging || inAir || targetX != null) {
                return;
            }
            int dice = random.nextInt(100);
            if (dice < 30) {
                Rectangle screen = getWorkArea();
                targetX = screen.x + random.nextInt(Math.max(1, screen.width - frame.getWidth()));
            } else if (dice < 50) {
                jumpToRandomWindow(frame, random);
            }
        }).start();

        // Примерно 60 раз в секунду двигает питомца
        new Timer(16, e -> {
            if (!dragging) {
                move(frame);
            }
            // Куда движемся по горизонтали: от этого зависит, в какую сторону смотрит котик
            double moveX = inAir ? jumpSpeedX : targetX != null ? targetX - frame.getX() : 0;
            label.setIcon(cat.next(inAir || dragging, targetX != null, moveX));
        }).start();
    }

    private static void move(JFrame frame) {
        Rectangle screen = getWorkArea();
        int x = frame.getX();
        int y = frame.getY();
        int feet = y + frame.getHeight(); // нижний край питомца

        // Опора под ногами
        int ground = findGround(x + frame.getWidth() / 2, feet, frame.getHeight());

        if (fallSpeed < 0 || feet < ground) {
            // В воздухе
            if (!inAir) {
                inAir = true;
                jumpX = x;
                targetX = null;
            }
            fallSpeed += GRAVITY;
            jumpX += jumpSpeedX;
            x = (int) Math.round(jumpX);
            y += fallSpeed;
            if (fallSpeed > 0) {
                y = Math.min(y, ground - frame.getHeight()); // приземление
            }
        } else {
            // Стоим на окне или на панели задач
            y = ground - frame.getHeight();
            fallSpeed = 0;
            jumpSpeedX = 0;
            inAir = false;

            if (targetX != null) {
                if (Math.abs(targetX - x) <= WALK_SPEED) {
                    x = targetX;
                    targetX = null;
                } else {
                    x += targetX > x ? WALK_SPEED : -WALK_SPEED;
                }
            }
        }

        x = Math.max(screen.x, Math.min(x, screen.x + screen.width - frame.getWidth()));
        frame.setLocation(x, y);
    }

    // Ближайшая опора под ногами: верх какого-то окна или панель задач
    private static int findGround(int centerX, int feet, int height) {
        Rectangle screen = getWorkArea();
        int ground = screen.y + screen.height;
        for (int i = 0; i < windows.size(); i++) {
            Rectangle w = windows.get(i);
            boolean under = centerX >= w.x && centerX < w.x + w.width && w.y >= feet;
            boolean roomAbove = w.y - height >= screen.y;
            if (under && roomAbove && w.y < ground && !isCovered(i, centerX)) {
                ground = w.y;
            }
        }
        return ground;
    }

    // Закрыт ли верх окна номер i другим окном, лежащим выше
    private static boolean isCovered(int i, int x) {
        int top = windows.get(i).y;
        for (int j = 0; j < i; j++) {
            if (windows.get(j).contains(x, top)) {
                return true;
            }
        }
        return false;
    }

    private static void jumpToRandomWindow(JFrame frame, Random random) {
        Rectangle screen = getWorkArea();
        List<Point> spots = new ArrayList<>(); // куда можно приземлиться
        for (int i = 0; i < windows.size(); i++) {
            Rectangle w = windows.get(i);
            int center = w.x + w.width / 2;
            boolean onScreen = center > screen.x && center < screen.x + screen.width;
            boolean roomAbove = w.y - frame.getHeight() >= screen.y;
            if (onScreen && roomAbove && w.y < screen.y + screen.height && !isCovered(i, center)) {
                spots.add(new Point(center - frame.getWidth() / 2, w.y - frame.getHeight()));
            }
        }
        if (spots.isEmpty()) {
            return;
        }

        Point spot = spots.get(random.nextInt(spots.size()));
        // Верхняя точка прыжка на 60 пикселей выше старта и цели
        int peak = Math.min(frame.getY(), spot.y) - 60;
        int up = (int) Math.ceil(Math.sqrt(2.0 * GRAVITY * (frame.getY() - peak)));
        double time = (double) up / GRAVITY + Math.sqrt(2.0 * (spot.y - peak) / GRAVITY);

        fallSpeed = -up;
        jumpSpeedX = (spot.x - frame.getX()) / time;
        jumpX = frame.getX();
        inAir = true;
    }

    // Экран без панели задач
    private static Rectangle getWorkArea() {
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    }
}
