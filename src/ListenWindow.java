import javax.swing.*;
import java.awt.*;

// Окошко слева снизу и восклицательный знак над Ланой
public class ListenWindow {

    private final JWindow box = new JWindow();
    private final JLabel text = label(14);
    private final JWindow mark = new JWindow();

    public ListenWindow() {
        setup(box, text);
        JLabel sign = label(30);
        sign.setText("!");
        sign.setForeground(new Color(255, 190, 60));
        setup(mark, sign);
    }

    // message = null: окошко прячется
    public void show(String message) {
        if (message == null) {
            box.setVisible(false);
            return;
        }
        if (!message.equals(text.getText()) || !box.isVisible()) {
            text.setText(message);
            box.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            box.setLocation(screen.x + 12, screen.y + screen.height - box.getHeight() - 12);
            box.setVisible(true);
        }
    }

    public void mark(boolean visible, Rectangle dog) {
        if (visible) {
            mark.setLocation(dog.x + (dog.width - mark.getWidth()) / 2, Math.max(0, dog.y - 10));
        }
        if (mark.isVisible() != visible) {
            mark.setVisible(visible);
        }
    }

    private static JLabel label(int size) {
        JLabel label = new JLabel(" ", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(new Color(25, 25, 35, 200));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                super.paintComponent(g);
            }
        };
        label.setFont(new Font("SansSerif", Font.BOLD, size));
        label.setForeground(Color.WHITE);
        label.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        return label;
    }

    private static void setup(JWindow window, JLabel label) {
        window.setBackground(new Color(0, 0, 0, 0));
        window.setAlwaysOnTop(true);
        window.setFocusableWindowState(false); // не отбирает клавиатуру
        window.setContentPane(label);
        window.pack();
    }
}
