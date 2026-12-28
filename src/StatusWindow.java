import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

// Полупрозрачное окошко «Состояние Ланы» с двумя шкалами, висит поверх всего
public class StatusWindow {

    // Непрозрачность фона: 0 невидимо, 255 сплошное. 77 = прозрачно на 70%
    private static final int ALPHA = 77;

    private static final int WIDTH = 330;
    private static final int HEIGHT = 110;
    private static final int BAR_X = 80;
    private static final int BAR_WIDTH = 120;

    private final JFrame frame = new JFrame();
    private int play = 0;   // 0..100
    private int hunger = 0; // 0..100
    private long nextRaise; // когда снова подняться наверх

    private final JPanel panel = new JPanel() {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(new Color(25, 25, 35, ALPHA)); // цвет как у панели справа
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);

            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            text(g2, "Состояние Ланы", 14, 24);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
            String playText = play >= 80 ? "очень хочет!" : play >= 40 ? "хочет играть" : "спокойна";
            String hungerText = hunger >= 80 ? "очень голодная!" : hunger >= 40 ? "голодная" : "сыта";
            bar(g2, "Игра", play, playText, 56, new Color(90, 180, 255));
            bar(g2, "Голод", hunger, hungerText, 86, new Color(255, 160, 70));
            g2.dispose();
        }
    };

    public StatusWindow() {
        frame.setUndecorated(true);
        frame.setBackground(new Color(0, 0, 0, 0));
        frame.setAlwaysOnTop(true);
        frame.setType(Window.Type.UTILITY);  // без значка на панели задач
        frame.setFocusableWindowState(false); // не забирает клавиатуру у других программ

        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(WIDTH, HEIGHT));
        frame.setContentPane(panel);

        // Окошко можно перетаскивать
        MouseAdapter mouse = new MouseAdapter() {
            private Point start;

            @Override
            public void mousePressed(MouseEvent e) {
                start = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                frame.setLocation(e.getXOnScreen() - start.x, e.getYOnScreen() - start.y);
            }
        };
        panel.addMouseListener(mouse);
        panel.addMouseMotionListener(mouse);
        frame.pack();

        // Сначала появляется в правом верхнем углу
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setLocation(screen.x + screen.width - WIDTH - 20, screen.y + 20);
    }

    // Кнопка меню: показать или спрятать
    public void toggle() {
        frame.setVisible(!frame.isVisible());
    }

    public void update(double wantPlay, double hungerValue) {
        if (!frame.isVisible()) {
            return;
        }
        int newPlay = (int) wantPlay;
        int newHunger = (int) hungerValue;
        if (newPlay != play || newHunger != hunger) {
            play = newPlay;
            hunger = newHunger;
            frame.repaint();
        }
        // Остаётся выше всех окон, и Ланы тоже
        long now = System.currentTimeMillis();
        if (now >= nextRaise) {
            nextRaise = now + 200;
            frame.toFront();
        }
    }

    private static void bar(Graphics2D g, String name, int value, String state, int y, Color color) {
        text(g, name, 14, y);
        g.setColor(new Color(255, 255, 255, 60));
        g.fillRoundRect(BAR_X - 16, y - 10, BAR_WIDTH, 10, 10, 10);
        g.setColor(color);
        g.fillRoundRect(BAR_X - 16, y - 10, BAR_WIDTH * value / 100, 10, 10, 10);
        text(g, state, BAR_X + BAR_WIDTH - 6, y);
    }

    // Белый текст с тенью, чтобы читался и на светлом фоне
    private static void text(Graphics2D g, String s, int x, int y) {
        g.setColor(new Color(0, 0, 0, 200));
        g.drawString(s, x + 1, y + 1);
        g.setColor(Color.WHITE);
        g.drawString(s, x, y);
    }
}
