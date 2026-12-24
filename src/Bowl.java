import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

// Отдельное окно с миской: её можно перетаскивать, без опоры она падает
public class Bowl {

    // Где миска нарисована внутри кадра cat/eat_0.png (кот смотрит влево)
    public static final int X_IN_FRAME = 5;
    public static final int Y_IN_FRAME = 73;
    public static final int WIDTH = 38;
    public static final int HEIGHT = 14;

    private final JFrame frame = new JFrame();
    private boolean dragging = false;
    private int fallSpeed = 0;

    public Bowl() {
        frame.setUndecorated(true);
        frame.setBackground(new Color(0, 0, 0, 0));
        frame.setAlwaysOnTop(true);
        frame.setType(Window.Type.UTILITY); // без значка на панели задач

        JLabel label = new JLabel(new ImageIcon(cutBowl()));
        frame.setContentPane(label);

        MouseAdapter mouse = new MouseAdapter() {
            private Point start;

            @Override
            public void mousePressed(MouseEvent e) {
                start = e.getPoint();
                dragging = true;
                fallSpeed = 0;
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
        frame.pack();
    }

    public void show(int x, int y) {
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        x = Math.max(screen.x, Math.min(x, screen.x + screen.width - WIDTH));
        dragging = false;
        fallSpeed = 0;
        frame.setLocation(x, y);
        frame.setVisible(true);
    }

    public void hide() {
        frame.setVisible(false);
    }

    // Падает, пока не долетит до опоры (ground)
    public void fall(int ground, int gravity) {
        int bottom = frame.getY() + HEIGHT;
        if (bottom < ground) {
            fallSpeed += gravity;
            frame.setLocation(frame.getX(), Math.min(bottom + fallSpeed, ground) - HEIGHT);
        } else {
            fallSpeed = 0;
            frame.setLocation(frame.getX(), ground - HEIGHT);
        }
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

    // Вырезает миску из кадра еды и убирает попавшие в вырез чёрные пиксели лапы
    private static BufferedImage cutBowl() {
        File file = new File("cat/eat_0.png");
        try {
            BufferedImage source = ImageIO.read(file);
            BufferedImage bowl = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
            for (int x = 0; x < WIDTH; x++) {
                for (int y = 0; y < HEIGHT; y++) {
                    int argb = source.getRGB(X_IN_FRAME + x, Y_IN_FRAME + y);
                    Color c = new Color(argb, true);
                    if (c.getRed() > 80 && c.getRed() > c.getBlue() + 20) {
                        bowl.setRGB(x, y, argb);
                    }
                }
            }
            return bowl;
        } catch (IOException e) {
            throw new RuntimeException("Не найден кадр: " + file.getAbsolutePath(), e);
        }
    }
}