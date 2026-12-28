import javax.swing.*;
import java.awt.*;

// Окошки Ланы в стиле панели справа
public class LanaDialog {

    // yes может быть null: тогда будет только одна кнопка «Понятно»
    public static void show(String message, Runnable yes) {
        JDialog dialog = new JDialog();
        dialog.setUndecorated(true);
        dialog.setBackground(new Color(0, 0, 0, 0));
        dialog.setAlwaysOnTop(true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel panel = new JPanel(new BorderLayout(0, 14)) {
            @Override
            protected void paintComponent(Graphics g) {
                paintRound(g, this, 210);
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JLabel text = new JLabel(message, SwingConstants.CENTER);
        text.setForeground(Color.WHITE);
        panel.add(text, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(1, 0, 8, 0));
        buttons.setOpaque(false);
        if (yes != null) {
            JButton open = button("Открыть");
            open.addActionListener(e -> {
                dialog.dispose();
                yes.run();
            });
            buttons.add(open);
        }
        JButton close = button(yes != null ? "Позже" : "Понятно");
        close.addActionListener(e -> dialog.dispose());
        buttons.add(close);
        panel.add(buttons, BorderLayout.SOUTH);

        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
    }

    private static JButton button(String text) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                // Светлее фона окна, при наведении ещё светлее
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, getModel().isRollover() ? 80 : 35));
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
        b.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        return b;
    }

    private static void paintRound(Graphics g, JComponent c, int alpha) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(25, 25, 35, alpha)); // цвет как у панели справа
        g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), 14, 14);
        g2.dispose();
    }
}
