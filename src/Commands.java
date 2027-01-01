// Помнит, какую команду Лана выполняет и слушает ли она сейчас
public class Commands {

    public enum Order { NONE, LISTEN, SIT, LIE, STAY, COME, SLEEP, BARK, WALK, BALL, FOOD,
                        OPEN, YES, NO, CANCEL, WAIT_BALL, WAIT_FOOD }

    private static final long SESSION = 20_000; // 20 секунд ждёт команду после имени

    private Order order = Order.NONE;
    private long since;
    private long end;
    private long listenUntil;

    // Разбирает фразу. null = обращались не к Лане
    public Order parse(String phrase) {
        String text = " " + phrase + " ";
        boolean named = text.contains(" лана ");
        if (!named && !isListening()) {
            return null;
        }
        Order found =
                has(text, "отмена") ? Order.CANCEL :
                has(text, "нет", "не она") ? Order.NO :
                has(text, "да", "это она") ? Order.YES :
                has(text, "открой") ? Order.OPEN :
                has(text, "сидеть", "сядь") ? Order.SIT :
                has(text, "лежать", "ляг") ? Order.LIE :
                has(text, "стоять", "стой") ? Order.STAY :
                has(text, "ко мне") ? Order.COME :
                has(text, "спать") ? Order.SLEEP :
                has(text, "голос") ? Order.BARK :
                has(text, "гуляй") ? Order.WALK :
                has(text, "мячик") ? Order.BALL :
                has(text, "кушать") ? Order.FOOD :
                named ? Order.LISTEN : null;
        if (found == Order.LISTEN) {
            keepListening();
        } else if (found != null) {
            stopListening(); // команда получена: дальше снова нужно имя
        }
        return found;
    }

    private static boolean has(String text, String... words) {
        for (String word : words) {
            if (text.contains(" " + word + " ")) {
                return true;
            }
        }
        return false;
    }

    public void keepListening() {
        listenUntil = System.currentTimeMillis() + SESSION;
    }

    public void stopListening() {
        listenUntil = 0;
    }

    public boolean isListening() {
        return System.currentTimeMillis() < listenUntil;
    }

    public void set(Order next, double seconds) {
        order = next;
        since = System.currentTimeMillis();
        end = since + (long) (seconds * 1000);
    }

    public void clear() {
        order = Order.NONE;
    }

    public Order current() {
        if (order != Order.NONE && System.currentTimeMillis() >= end) {
            order = Order.NONE;
        }
        return order;
    }

    public boolean isActive() {
        return current() != Order.NONE;
    }

    public long age() {
        return System.currentTimeMillis() - since;
    }
}
