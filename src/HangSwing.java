import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

// Физика щенка, который висит на курсоре: несколько маятников на движущейся опоре
public class HangSwing {

    // Настройки физики
    private static final double GRAVITY = 1500;   // пикселей в секунду за секунду
    private static final double AIR = 3.0;        // насколько тело отстаёт при ровном движении
    private static final double DAMPING = 1.8;    // больше = быстрее перестаёт качаться
    private static final double LIMIT = 1.4;      // наибольший угол, около 80 градусов

    // Один маятник. Угол 0 = висит вниз, плюс = отклонён вправо по экрану
    private static class Pendulum {
        final double length;
        double angle;
        double speed;

        Pendulum(double length) {
            this.length = length;
        }

        void step(double vx, double ax, double ay, double dt) {
            double force = -(GRAVITY - ay) * Math.sin(angle) - (ax + AIR * vx) * Math.cos(angle);
            speed += (force / length - DAMPING * speed) * dt;
            angle += speed * dt;
            if (Math.abs(angle) > LIMIT) {
                angle = Math.signum(angle) * LIMIT;
                speed *= -0.3;
            }
        }
    }

    // Разные длины, поэтому части качаются не в такт
    private final Pendulum body = new Pendulum(45);
    private final Pendulum frontLeg = new Pendulum(20);
    private final Pendulum hindLeg = new Pendulum(27);
    private final Pendulum tail = new Pendulum(14);
    private final Pendulum[] all = {body, frontLeg, hindLeg, tail};

    private final BufferedImage head = read("head");
    private final BufferedImage torso = read("torso");
    private final BufferedImage near = read("near");
    private final BufferedImage far = read("far");
    private final BufferedImage tailImage = read("tail");

    private double x, y, vx, vy;
    private long last;

    // Щенка только что подхватили: начинаем из покоя
    public void reset(double mouthX, double mouthY) {
        x = mouthX;
        y = mouthY;
        vx = 0;
        vy = 0;
        last = System.nanoTime();
        for (Pendulum p : all) {
            p.angle = 0;
            p.speed = 0;
        }
    }

    // Где сейчас пасть на экране
    public void update(double mouthX, double mouthY) {
        long now = System.nanoTime();
        double dt = Math.max(0.005, Math.min(0.033, (now - last) / 1e9));
        last = now;
        move(mouthX, mouthY, dt);
    }

    void move(double mouthX, double mouthY, double dt) {
        double oldVx = vx;
        double oldVy = vy;
        // Сглаживаем: мышь присылает движения неровно
        vx += ((mouthX - x) / dt - vx) * 0.3;
        vy += ((mouthY - y) / dt - vy) * 0.3;
        x = mouthX;
        y = mouthY;
        double ax = clamp((vx - oldVx) / dt, 12_000);
        double ay = clamp((vy - oldVy) / dt, 1_200);
        for (Pendulum p : all) {
            p.step(clamp(vx, 1_500), ax, ay, dt);
        }
    }

    double angle() {
        return body.angle;
    }

    private static double clamp(double value, double max) {
        return Math.max(-max, Math.min(max, value));
    }

    // Собирает картинку из частей. faceRight = куда смотрит щенок
    public BufferedImage render(boolean faceRight) {
        BufferedImage image = new BufferedImage(180, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double side = faceRight ? 1 : -1; // рисуем вправо, потом отражаем
        if (!faceRight) {
            g.translate(180, 0);
            g.scale(-1, 1);
        }
        double torsoAngle = side * body.angle - 0.1;
        // Задние части тела рисуются первыми
        part(g, far, torsoAngle, 5, 19, side * hindLeg.angle - 0.07);
        part(g, far, torsoAngle, 8, 7, side * frontLeg.angle + 0.38);
        part(g, tailImage, torsoAngle, -4, 20, side * tail.angle - 0.95);
        part(g, torso, torsoAngle, 0, 0, torsoAngle);
        part(g, near, torsoAngle, -3, 22, side * hindLeg.angle - 0.25);
        part(g, near, torsoAngle, 5, 10, side * frontLeg.angle + 0.17);

        Graphics2D h = (Graphics2D) g.create();
        h.rotate(-side * body.angle * 0.15, 118, 40); // голова качается чуть-чуть, пасть на месте
        h.drawImage(head, 0, 0, null);
        h.dispose();

        // Прозрачная точка под стрелкой, чтобы клики проходили в меню
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(117, 39, 3, 3);
        g.dispose();
        return image;
    }

    // Часть тела крепится к туловищу в точке (dx, dy) от шеи и висит под своим углом
    private static void part(Graphics2D g, BufferedImage image, double torsoAngle,
                             double dx, double dy, double angle) {
        double cos = Math.cos(torsoAngle);
        double sin = Math.sin(torsoAngle);
        Graphics2D c = (Graphics2D) g.create();
        c.translate(96 + dx * cos + dy * sin, 56 - dx * sin + dy * cos);
        c.rotate(-angle);
        c.drawImage(image, -90, -40, null);
        c.dispose();
    }

    private static BufferedImage read(String name) {
        return Res.read("dog/hang_" + name + ".png");
    }
}
