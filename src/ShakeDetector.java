import java.util.ArrayDeque;

// Отличает сильную тряску мышью от обычного движения
public class ShakeDetector {

    // Настройки: увеличь числа, чтобы стряхнуть щенка было труднее
    private static final int MIN_SWING = 60;       // длина одного рывка в пикселях
    private static final double MIN_SPEED = 0.6;   // пикселей в миллисекунду (600 в секунду)
    private static final int SWINGS_NEEDED = 5;    // сколько разворотов
    private static final long WINDOW_MS = 1200;    // за какое время

    private final ArrayDeque<Long> swings = new ArrayDeque<>(); // когда были быстрые развороты
    private final Axis horizontal = new Axis();
    private final Axis vertical = new Axis();

    // Один рывок вдоль одной оси
    private class Axis {
        private int direction = 0;
        private int distance = 0;
        private long start = 0;
        private long lastMove = 0;

        void add(int delta, long now) {
            if (Math.abs(delta) < 3) {
                return; // дрожание руки не считаем
            }
            int newDirection = Integer.signum(delta);
            boolean turned = newDirection != direction;
            if (turned && distance >= MIN_SWING
                    && distance >= MIN_SPEED * Math.max(1, lastMove - start)) {
                swings.add(now);
            }
            if (turned || now - lastMove > 150) { // развернулись или остановились
                direction = newDirection;
                distance = 0;
                start = now - 16; // этот шаг длился примерно один тик
            }
            distance += Math.abs(delta);
            lastMove = now;
        }
    }

    // Передаём, насколько пользователь сдвинул мышь. true = стряхнул
    public boolean add(int dx, int dy, long now) {
        horizontal.add(dx, now);
        vertical.add(dy, now);
        while (!swings.isEmpty() && now - swings.peek() > WINDOW_MS) {
            swings.poll();
        }
        return swings.size() >= SWINGS_NEEDED;
    }

    public void reset() {
        swings.clear();
        horizontal.distance = 0;
        vertical.distance = 0;
    }
}
