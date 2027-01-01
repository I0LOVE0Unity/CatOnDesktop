import javax.swing.JFrame;
import java.awt.*;
import java.util.Random;

// Скрытые шкалы (играть и спать) и охота за курсором
public class Brain {

    // Настройки: уменьши числа, чтобы быстро всё проверить
    private static final double BORED_SECONDS = 120; // за сколько захочется играть
    private static final double AWAKE_SECONDS = 300; // за сколько захочется спать
    private static final double NAP_SECONDS = 60;    // сколько спит

    private enum State { NONE, STALK, CHASE, POUNCE, SWAT, GRAB, SLEEP }

    // Где лапы на кадре 180x120, когда щенок смотрит влево
    private static final Point SWAT_PAW = new Point(48, 80);
    private static final Point GRAB_PAW = new Point(DogAnimation.MOUTH_X, DogAnimation.MOUTH_Y); // чуть перед лапами, чтобы клики проходили

    private final JFrame frame;
    private final DogAnimation dog;
    private final Random random = new Random();
    private Robot robot;

    private State state = State.NONE;
    private double wantPlay = 0;  // 0..100
    private double wantSleep = 0; // 0..100
    private long since;           // когда началось состояние
    private long last = System.currentTimeMillis();
    private long nextNudge;
    private final ShakeDetector shake = new ShakeDetector();
    private Point lastSet;        // где курсор был в прошлый раз
    private Point offset = new Point(); // насколько щенок сейчас сдвинул курсор
    private long restUntil;       // передышка после того, как отпустил
    private long nextDecision;
    private Point jumpFrom;
    private boolean faceRight;

    public Brain(JFrame frame, DogAnimation dog) {
        this.frame = frame;
        this.dog = dog;
        try {
            robot = new Robot();
        } catch (AWTException e) {
            robot = null; // курсор трогать нельзя, остальное работает
        }
    }

    // Насколько хочется играть: 0..100
    public double wantPlay() {
        return wantPlay;
    }

    public boolean isActive() {
        return state != State.NONE;
    }

    public boolean isHunting() {
        return state != State.NONE && state != State.SLEEP;
    }

    // Щенок висит в воздухе по нашей воле: гравитацию не применять
    public boolean holdsDog() {
        return state == State.POUNCE || state == State.GRAB;
    }

    // Выдали мяч
    public void calm() {
        wantPlay = 0;
        stop();
    }

    public void stop() {
        if (state != State.NONE && state != State.SLEEP) {
            rest(2);
        }
        state = State.NONE;
        dog.pose = null;
    }

    private void rest(double seconds) {
        restUntil = Math.max(restUntil, System.currentTimeMillis() + (long) (seconds * 1000));
    }

    // Чем выше шкала, тем вероятнее охота. Спрашиваем раз в секунду
    private boolean feelsLikePlaying(long now) {
        if (now < restUntil || now < nextDecision) {
            return false;
        }
        nextDecision = now + 1000;
        if (wantPlay >= 100) {
            return true;
        }
        double eagerness = Math.max(0, wantPlay - 30) / 70; // ниже 30 не хочет совсем
        return random.nextDouble() < 0.15 * eagerness * eagerness;
    }

    // Команда «спать»
    public void sleep() {
        stop();
        wantSleep = 100;
        go(State.SLEEP, "sleep");
    }

    // Позвали по имени или дали другую команду: сон проходит
    public void wake() {
        wantSleep = Math.min(wantSleep, 40);
        stop();
    }

    // Навели курсор на спящего щенка
    public void hover() {
        if (state == State.SLEEP) {
            wantSleep = 40;
            go(State.STALK, "surprise");
        }
    }

    // Вызывается примерно 60 раз в секунду
    public void update(boolean dragging, boolean inAir) {
        long now = System.currentTimeMillis();
        double seconds = Math.min(1, (now - last) / 1000.0);
        last = now;

        if (state == State.SLEEP) {
            wantSleep -= seconds * 100 / NAP_SECONDS;
            if (wantSleep <= 0 || inAir || dragging) {
                stop();
            }
            return;
        }
        wantSleep = Math.min(100, wantSleep + seconds * 100 / AWAKE_SECONDS);
        wantPlay = Math.min(100, wantPlay + seconds * 100 / BORED_SECONDS);

        if (dragging || dog.isBusy()) {
            stop();
            return;
        }
        Point c = cursor();
        if (state != State.NONE && DesktopWindows.escapeDown()) {
            wantPlay = Math.min(wantPlay, 30); // аварийный выход
            stop();
            rest(60);
            return;
        }
        if (state == State.NONE) {
            if (inAir) {
                return;
            }
            if (wantSleep >= 100) {
                state = State.SLEEP;
                dog.pose = "sleep";
            } else if (c != null && feelsLikePlaying(now)) {
                attack();
            }
            return;
        }
        if (c == null) {
            stop();
            return;
        }

        long time = now - since;
        switch (state) {
            case STALK -> { // лает на курсор
                face(c);
                if (time > 1200) go(State.CHASE, "chase");
            }
            case CHASE -> chase(c, time, inAir);
            case POUNCE -> pounce(c, time);
            case SWAT -> swat(c, time, now);
            case GRAB -> grab(c, time, now);
            default -> { }
        }
    }

    private void attack() {
        go(State.STALK, "hunt");
    }

    private void go(State next, String pose) {
        state = next;
        dog.pose = pose;
        since = System.currentTimeMillis();
    }

    private void finish() {
        if (wantPlay < 100) {
            wantPlay = Math.max(0, wantPlay - 15); // чуть наигрался
        }
        stop();
    }

    private void face(Point c) {
        faceRight = c.x > frame.getX() + frame.getWidth() / 2;
        dog.face(faceRight);
    }

    private int pawX(Point paw) {
        return faceRight ? frame.getWidth() - paw.x : paw.x;
    }

    private void chase(Point c, long time, boolean inAir) {
        face(c);
        int target = c.x - pawX(SWAT_PAW);
        int dx = target - frame.getX();
        if (time > 5000) {
            finish(); // не догнал
        } else if (inAir) {
            return;
        } else if (Math.abs(dx) > 40) {
            frame.setLocation(frame.getX() + Integer.signum(dx) * 5, frame.getY());
        } else {
            int height = frame.getY() + SWAT_PAW.y - c.y; // насколько курсор выше лап
            if (height > 400 || height < -70) {
                finish(); // не достать
            } else if (height > 30) {
                jumpFrom = frame.getLocation();
                go(State.POUNCE, "pounce");
            } else {
                go(State.SWAT, "swat");
            }
        }
    }

    private void pounce(Point c, long time) {
        double t = Math.min(1, time / 450.0);
        int x = c.x - pawX(GRAB_PAW);
        int y = c.y - GRAB_PAW.y;
        double arc = 60 * 4 * t * (1 - t);
        frame.setLocation((int) (jumpFrom.x + (x - jumpFrom.x) * t),
                (int) (jumpFrom.y + (y - jumpFrom.y) * t - arc));
        if (t >= 1) {
            catchCursor(c);
        }
    }

    private void swat(Point c, long time, long now) {
        face(c);
        Point paw = new Point(frame.getX() + pawX(SWAT_PAW), frame.getY() + SWAT_PAW.y);
        if (paw.distance(c) > 90) {
            go(State.CHASE, "chase"); // курсор убежал
        } else if (time > 2000) {
            catchCursor(c);
        } else if (now >= nextNudge && robot != null && !DesktopWindows.mouseDown()) {
            nextNudge = now + 400;
            robot.mouseMove(c.x + (faceRight ? 7 : -7), c.y + random.nextInt(9) - 4);
        }
    }

    private void catchCursor(Point c) {
        lastSet = c;
        offset = new Point();
        shake.reset();
        nextNudge = 0;
        go(State.GRAB, "grab");
    }

    // Висит на курсоре и ездит вместе с ним, а тот ёрзает
    private void grab(Point c, long time, long now) {
        if (robot == null) {
            finish();
            return;
        }
        // Всё, что изменилось с прошлого раза, сделал пользователь
        if (shake.add(c.x - lastSet.x, c.y - lastSet.y, now)) {
            if (wantPlay < 100) {
                wantPlay = Math.max(0, wantPlay - 30);
            }
            stop();
            dog.react("sad", 4000);
            rest(4); // стряхнули: щенок падает и отдыхает
            return;
        }
        // Чем сильнее хотел играть, тем дольше держит. На 100 не отпускает
        if (wantPlay < 100 && time > 2000 + wantPlay * 60) {
            finish();
            return;
        }
        lastSet = c;
        // Пока кнопка зажата, не ёрзаем: чтобы можно было нажать «Выдать мяч»
        if (now >= nextNudge && !DesktopWindows.mouseDown()) {
            nextNudge = now + 60;
            Point base = new Point(c.x - offset.x, c.y - offset.y);
            robot.mouseMove(base.x + random.nextInt(13) - 6, base.y + random.nextInt(13) - 6);
            Point moved = cursor();
            if (moved != null) {
                offset = new Point(moved.x - base.x, moved.y - base.y);
                lastSet = moved;
            }
        }
        frame.setLocation(lastSet.x - pawX(GRAB_PAW), lastSet.y - GRAB_PAW.y);
    }

    private static Point cursor() {
        PointerInfo info = MouseInfo.getPointerInfo();
        return info == null ? null : info.getLocation();
    }
}