import javax.swing.ImageIcon;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

// Хранит кадры щенка и решает, какой показать сейчас
public class DogAnimation {

    // Где пасть в кадре "висит", когда щенок смотрит влево
    public static final int MOUTH_X = 62;
    public static final int MOUTH_Y = 41;

    // Где пасть, когда щенок смотрит вправо и несёт мяч
    public static final int BALL_MOUTH_X = 107;
    public static final int BALL_MOUTH_Y = 89;

    // [0] = смотрит влево, [1] = вправо (как на рисунке)
    private final ImageIcon[][] stand = load("stand", 8);
    private final ImageIcon[][] walk = load("walk", 8);
    private final ImageIcon[][] run = load("run", 8);
    private final ImageIcon[][] jump = load("jump", 5);
    private final ImageIcon[][] sit = load("sit", 8);
    private final ImageIcon[][] lie = load("lie", 6);
    private final ImageIcon[][] sleep = load("sleep", 6);
    private final ImageIcon[][] surprise = load("surprise", 6);
    private final ImageIcon[][] sad = load("sad", 6);
    private final ImageIcon[][] joy = load("joy", 8);
    private final ImageIcon[][] bark = load("bark", 6);
    private final ImageIcon[][] eat = loadEat();
    private final HangSwing swing = new HangSwing();        // висит на курсоре: считается физикой
    private boolean hanging = false;

    // Те же кадры, но с мячом в зубах
    private final ImageIcon[][] standBall = withBall("stand", 89, 89, 89, 89, 89, 89, 89, 89);
    private final ImageIcon[][] walkBall = withBall("walk", 89, 90, 90, 89, 89, 89, 90, 89);
    private final ImageIcon[][] runBall = withBall("run", 89, 89, 89, 89, 89, 89, 89, 89);
    private final ImageIcon[][] jumpBall = withBall("jump", 88, 83, 84, 84, 86);
    public boolean carrying = false; // мяч в зубах
    public boolean watching = false; // сидит и следит за мячом

    public String pose = null; // "hunt", "chase", "swat", "grab", "sleep", "surprise"
    public String order = null; // поза по команде: "sit", "lie", "stand", "surprise"
    private Item item = null;  // чем щенок занят: миска, мяч или ничем
    private long end = 0;      // когда закончит

    private String mood = null; // короткая реакция: "joy", "sad", "bark"
    private long moodEnd = 0;

    private ImageIcon[][] current = stand;
    private int ticks = 0;
    private int stride = 0;   // сколько пикселей прошёл этой походкой
    private int direction = 0;

    // Начать есть или играть: 10-20 секунд, прерванное продолжается
    public void start(Item what, boolean faceRight) {
        if (what.left <= 0) {
            what.left = 10_000 + (long) (Math.random() * 10_001);
        }
        item = what;
        mood = null;
        end = System.currentTimeMillis() + what.left;
        direction = faceRight ? 1 : 0;
    }

    // Прервали: запоминаем, сколько осталось
    public void stop() {
        item.left = Math.max(0, end - System.currentTimeMillis());
        item = null;
    }

    public void react(String name, long millis) {
        mood = name;
        moodEnd = System.currentTimeMillis() + millis;
    }

    public boolean isReacting() {
        return mood != null;
    }

    // Поела и радуется, высунув язык
    public boolean isHappy() {
        return "joy".equals(mood);
    }

    public Item item() {
        return item;
    }

    public boolean isBusy() {
        return item != null;
    }

    public boolean isFacingRight() {
        return direction == 1;
    }

    public void face(boolean right) {
        direction = right ? 1 : 0;
    }

    // Вызывается каждый тик с положением окна: пока щенок висит, считаем качание
    public void swing(boolean dragged, int windowX, int windowY) {
        boolean now = dragged || item == null && "grab".equals(pose);
        double mouthX = windowX + (direction == 1 ? 180 - MOUTH_X : MOUTH_X);
        double mouthY = windowY + MOUTH_Y;
        if (now && !hanging) {
            swing.reset(mouthX, mouthY);
        } else if (now) {
            swing.update(mouthX, mouthY);
        }
        hanging = now;
    }

    public ImageIcon next(boolean dragging, boolean inAir, boolean walking, double moveX, int step) {
        long now = System.currentTimeMillis();
        if (item != null && now >= end) {
            item.left = 0; // доел или наигрался
            item = null;
            react("joy", 2500);
        }
        if (mood != null && (now >= moodEnd || walking || inAir || dragging)) {
            mood = null;
        }

        ImageIcon[][] wanted;
        if (hanging) {
            current = stand; // чтобы после виса анимация началась заново
            ticks = 0;
            if (moveX < 0) direction = 0;
            if (moveX > 0) direction = 1;
            return new ImageIcon(swing.render(direction == 1));
        }
        if (pose != null && item == null) {
            wanted = switch (pose) {
                case "hunt" -> bark;
                case "chase" -> run;
                case "swat" -> joy;
                case "pounce" -> jump;
                case "surprise" -> surprise;
                default -> sleep;
            };
        } else if (inAir) {
            wanted = jump;
        } else if (walking) {
            wanted = step >= 3 ? run : walk;
        } else if (order != null) {
            wanted = switch (order) {
                case "lie" -> lie;
                case "stand" -> stand;
                case "surprise" -> surprise;
                default -> sit;
            };
        } else if (watching) {
            wanted = sit;
        } else if (item != null) {
            wanted = eat;
        } else if (mood != null) {
            wanted = mood.equals("joy") ? joy : mood.equals("sad") ? sad : bark;
        } else {
            // Сначала стоит, через 4 секунды садится
            wanted = current == sit || current == stand && ticks > 240 ? sit : stand;
        }
        if (carrying) {
            wanted = inAir ? jumpBall : walking ? (step >= 3 ? runBall : walkBall) : standBall;
        }
        if (wanted != current) {
            current = wanted;
            ticks = 0;
            stride = 0;
        }
        if (moveX < 0) direction = 0;
        if (moveX > 0) direction = 1;

        int speed = current == run || current == jump || current == runBall || current == jumpBall ? 5
               
                : current == sleep ? 25
                : current == stand || current == sit || current == standBall ? 14
                : current == eat ? 7
                : 9;
        ImageIcon[][] shown = current;
        int frame = ticks / speed;
        ticks++;
        boolean walks = current == walk || current == walkBall;
        if (walking && (walks || current == run || current == runBall)) {
            // Шаги зависят от пройденного пути, поэтому лапы меньше скользят
            stride += step;
            frame = stride / (walks ? 3 : 9);
        }
        if (current == sleep && ticks < 100) {
            shown = lie; // перед сном ложится
            frame = ticks / 17;
        }
        if (shown == jump || shown == jumpBall || shown == lie) {
            frame = Math.min(frame, shown[0].length - 1); // доиграл и замер
        } else {
            frame = frame % shown[0].length;              // по кругу
        }
        return shown[direction][frame];
    }

    private static ImageIcon[][] load(String name, int count) {
        BufferedImage[] frames = new BufferedImage[count];
        for (int i = 0; i < count; i++) {
            frames[i] = pad(read(name + "_" + i));
        }
        return icons(frames, name.equals("sleep"));
    }

    // Щенок наклонил голову к миске
    private static ImageIcon[][] loadEat() {
        BufferedImage bowl = read("bowl");
        BufferedImage[] frames = new BufferedImage[4];
        for (int i = 0; i < 4; i++) {
            frames[i] = pad(read("eat_" + i));
            put(frames[i], bowl, Item.BOWL_X, 0);
        }
        return icons(frames, false);
    }

    // Щенок с мячом в зубах. mouthY = высота пасти в каждом кадре
    private static ImageIcon[][] withBall(String name, int... mouthY) {
        BufferedImage ball = read("ball");
        BufferedImage[] frames = new BufferedImage[mouthY.length];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = pad(read(name + "_" + i));
            Graphics2D g = frames[i].createGraphics();
            g.drawImage(ball, BALL_MOUTH_X - ball.getWidth() / 2, mouthY[i] - ball.getHeight() / 2, null);
            g.dispose();
        }
        return icons(frames, false);
    }

    private static void put(BufferedImage frame, BufferedImage thing, int x, int up) {
        Graphics2D g = frame.createGraphics();
        g.drawImage(thing, frame.getWidth() - x - thing.getWidth(), frame.getHeight() - thing.getHeight() - up, null);
        g.dispose();
    }

    private static ImageIcon[][] icons(BufferedImage[] frames, boolean sleeping) {
        ImageIcon[][] result = new ImageIcon[2][frames.length];
        for (int i = 0; i < frames.length; i++) {
            BufferedImage right = frames[i];
            BufferedImage left = mirror(right);
            if (sleeping) {
                drawZ(left, 44, i);   // буквы рисуем после отражения,
                drawZ(right, 118, i); // чтобы Z не стала задом наперёд
            }
            result[0][i] = new ImageIcon(left);
            result[1][i] = new ImageIcon(right);
        }
        return result;
    }

    private static BufferedImage read(String name) {
        return Res.read("dog/" + name + ".png");
    }

    // Все кадры 180x120, лапы прижаты к нижнему краю
    private static BufferedImage pad(BufferedImage image) {
        BufferedImage result = new BufferedImage(180, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(image, (180 - image.getWidth()) / 2, 120 - image.getHeight() + 1, null);
        g.dispose();
        return result;
    }

    private static void drawZ(BufferedImage image, int x, int step) {
        Graphics2D g = image.createGraphics();
        for (int i = 0; i <= step / 2; i++) {
            g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 10 + i * 3));
            g.setColor(java.awt.Color.BLACK);
            g.drawString("z", x + i * 9 + 1, 65 - i * 13 + 1);
            g.setColor(java.awt.Color.WHITE);
            g.drawString("z", x + i * 9, 65 - i * 13);
        }
        g.dispose();
    }

    private static BufferedImage mirror(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(image, w, 0, -w, h, null); // отрицательная ширина отражает картинку
        g.dispose();
        return result;
    }
}