import javax.swing.*;
import java.awt.*;

// Полупрозрачное меню у правого края экрана, сворачивается в стрелку
public class SideMenu {

    private final JFrame frame = new JFrame();
    private final JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 6));
    private final JButton toggle = button("▶");

    public SideMenu() {
        frame.setUndecorated(true);
        frame.setBackground(new Color(0, 0, 0, 0));
        frame.setAlwaysOnTop(true);
        frame.setType(Window.Type.UTILITY); // без значка на панели задач

        JPanel root = new JPanel(new BorderLayout(6, 0));
        root.setOpaque(false);
        buttons.setOpaque(false);
        root.add(toggle, BorderLayout.WEST);
        root.add(buttons, BorderLayout.CENTER);
        frame.setContentPane(root);

        toggle.addActionListener(e -> {
            buttons.setVisible(!buttons.isVisible());
            toggle.setText(buttons.isVisible() ? "▶" : "◀");
            dock();
        });
    }

    // Новая кнопка: название и что она делает
    public JButton add(String text, Runnable action) {
        JButton b = button(text);
        b.addActionListener(e -> action.run());
        buttons.add(b);
        return b;
    }

    public void rename(JButton b, String text) {
        b.setText(text);
        dock(); // ширина могла измениться
    }

    public void show() {
        dock();
        frame.setVisible(true);
    }

    // Подгоняет размер и прижимает к правому краю
    private void dock() {
        frame.pack();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setLocation(screen.x + screen.width - frame.getWidth(),
                screen.y + (screen.height - frame.getHeight()) / 2);
        frame.repaint();
    }

    private static JButton button(String text) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Четвёртое число — непрозрачность: 0 невидимо, 255 сплошное
                g2.setColor(new Color(25, 25, 35, getModel().isRollover() ? 210 : 140));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setForeground(Color.WHITE);
        b.setMargin(new Insets(8, 10, 8, 10));
        b.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        return b;
    }
}