// Голод Ланы: растёт со временем и уменьшается, пока она ест из миски
public class Hunger {

    // Настройки: уменьши числа, чтобы быстро всё проверить
    private static final double HUNGRY_SECONDS = 180; // за сколько проголодается
    private static final double EAT_SECONDS = 15;     // за сколько наестся

    private double value = 0; // 0 = сыта, 100 = очень голодная
    private long last = System.currentTimeMillis();

    public void update(boolean eating) {
        long now = System.currentTimeMillis();
        double seconds = (now - last) / 1000.0;
        last = now;
        double change = eating ? -100 / EAT_SECONDS : 100 / HUNGRY_SECONDS;
        value = Math.max(0, Math.min(100, value + seconds * change));
    }

    public double value() {
        return value;
    }
}
