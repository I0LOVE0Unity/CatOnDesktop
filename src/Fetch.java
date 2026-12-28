import javax.swing.JFrame;
import java.awt.*;

// Игра в мяч: щенок берёт его в зубы, несёт к курсору и ждёт нового броска
public class Fetch {

    private enum State { NONE, CHASE, CARRY, WATCH, DROPPED }

    private static final long CARRY_LIMIT = 8000; // дольше не носит, бросает где стоит

    private final JFrame frame;
    private final DogAnimation dog;
    private final Item ball;
    private State state = State.NONE;
    private long since;    // когда взял мяч
    private long nextJump; // чтобы не прыгал без передышки
    private boolean paused; // щенок ест: мяч подождёт

    // Что щенку сделать в этот тик
    public Integer walkTo;   // куда бежать (null = стоять)
    public Point jumpTo;     // куда прыгнуть (null = не прыгать)
    public boolean hopDown;  // спрыгнуть с окна вниз

    public Fetch(JFrame frame, DogAnimation dog, Item ball) {
        this.frame = frame;
        this.dog = dog;
        this.ball = ball;
    }

    // Пока true, щенок занят мячом и ничем другим
    public boolean isBusy() {
        return !paused && (state == State.CHASE || state == State.CARRY || state == State.WATCH);
    }

    public boolean isCarrying() {
        return state == State.CARRY;
    }

    // Мяч выдали кнопкой
    public void begin() {
        state = State.CHASE;
    }

    // Щенка потащили мышкой: мяч выпадает и ждёт, пока его возьмут снова
    public void interrupt() {
        if (paused) {
            return; // просто клик по щенку во время еды
        }
        if (state == State.CARRY) {
            release();
        } else if (state == State.CHASE) {
            state = State.DROPPED;
        }
    }

    // Щенка оторвали от миски: ждущий мяч больше не активен
    public void cancelWaiting() {
        if (paused && state != State.NONE) {
            state = State.DROPPED;
        }
    }

    public void update(boolean inAir, Rectangle screen) {
        paused = dog.isBusy() || dog.isHappy();
        walkTo = null;
        jumpTo = null;
        hopDown = false;

        // Мяч убрали двойным кликом: играть больше не во что
        if (!ball.isVisible() && state != State.CARRY) {
            state = State.NONE;
        }

        // Мяч в руке у пользователя: сидим и следим за ним
        if (ball.isVisible() && ball.isDragging()) {
            state = State.WATCH;
        } else if (state == State.WATCH) {
            state = State.CHASE; // бросили
        }
        dog.watching = state == State.WATCH && !paused;
        dog.carrying = state == State.CARRY;
        if (paused) {
            return; // сначала доест и порадуется
        }

        if (state == State.WATCH) {
            Rectangle b = ball.getBounds();
            dog.face(b.x + b.width / 2 > frame.getX() + frame.getWidth() / 2);
        } else if (state == State.CHASE) {
            chase(inAir, screen);
        } else if (state == State.CARRY) {
            carry(inAir, screen);
        }
    }

    // Где должно быть окно щенка, чтобы пасть оказалась над точкой x
    private int standAt(int x, Rectangle screen) {
        boolean right = x > frame.getX() + frame.getWidth() / 2;
        int mouth = right ? DogAnimation.BALL_MOUTH_X : frame.getWidth() - DogAnimation.BALL_MOUTH_X;
        return Math.max(screen.x, Math.min(x - mouth, screen.x + screen.width - frame.getWidth()));
    }

    private void chase(boolean inAir, Rectangle screen) {
        Rectangle b = ball.getBounds();
        int target = standAt(b.x + b.width / 2, screen);
        if (inAir) {
            return;
        }
        int below = b.y + b.height - (frame.getY() + frame.getHeight()); // минус = мяч выше лап
        boolean close = Math.abs(target - frame.getX()) <= 6;
        if (close && Math.abs(below) <= 30 && ball.isSlow()) {
            ball.hide();
            state = State.CARRY;
            dog.carrying = true;
            since = System.currentTimeMillis();
            return;
        }
        long now = System.currentTimeMillis();
        if (below < -30 && ball.isStill() && now >= nextJump) {
            nextJump = now + 1500;
            jumpTo = new Point(target, b.y + b.height - frame.getHeight()); // мяч на окне выше
        } else if (below > 30 && Math.abs(target - frame.getX()) < 40) {
            hopDown = true; // мяч под окном, на котором стоит щенок
        } else if (!close) {
            walkTo = target;
        }
    }

    private void carry(boolean inAir, Rectangle screen) {
        PointerInfo info = MouseInfo.getPointerInfo();
        if (info == null) {
            release();
            return;
        }
        int target = standAt(info.getLocation().x, screen);
        boolean arrived = Math.abs(target - frame.getX()) <= 6;
        if (!inAir && (arrived || System.currentTimeMillis() - since > CARRY_LIMIT)) {
            release();
        } else if (!inAir) {
            walkTo = target;
        }
    }

    // Выпускает мяч из пасти: дальше он неактивен, пока его не возьмут
    private void release() {
        int mouth = dog.isFacingRight() ? DogAnimation.BALL_MOUTH_X
                : frame.getWidth() - DogAnimation.BALL_MOUTH_X;
        ball.show(frame.getX() + mouth - ball.width / 2,
                frame.getY() + DogAnimation.BALL_MOUTH_Y - ball.height / 2);
        state = State.DROPPED;
        dog.carrying = false;
    }
}