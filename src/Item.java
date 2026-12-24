import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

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
        x = Math.max(screen.x, Math.min(x, screen.x + screen.width - width));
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
        int bottom = frame.getY() + height;
        if (bottom < ground) {
            fallSpeed += gravity;
            frame.setLocation(frame.getX(), Math.min(bottom + fallSpeed, ground) - height);
        } else {
            fallSpeed = 0;
            frame.setLocation(frame.getX(), ground - height);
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

    private static BufferedImage read(String path) {
        return Res.read(path);
    }
}