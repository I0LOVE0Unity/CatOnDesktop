import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.*;
import javax.swing.SwingUtilities;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Слушает микрофон и отдаёт услышанные фразы. Работает без интернета (библиотека Vosk)
public class VoiceControl {

    private static final float RATE = 16000; // такую частоту ждёт модель

    // Распознаёт только эти фразы: так ошибок намного меньше. [unk] = всё остальное
    private static final String WORDS = "[\"лана\", \"сидеть\", \"сядь\", \"лежать\", \"ляг\", \"ко мне\","
            + " \"стоять\", \"стой\", \"спать\", \"голос\", \"гуляй\", \"мячик\", \"кушать\","
            + " \"открой\", \"да\", \"нет\", \"это она\", \"не она\", \"отмена\", \"[unk]\"]";

    private static final Pattern TEXT = Pattern.compile("\"text\"\\s*:\\s*\"(.*?)\"");

    private static String textOf(String json) {
        Matcher m = TEXT.matcher(json);
        return m.find() ? m.group(1) : "";
    }

    // heard вызывается в потоке Swing, поэтому из него можно двигать окна
    public static void start(BiConsumer<String, String> heard, BooleanSupplier needName) {
        Thread thread = new Thread(() -> listen(heard, needName));
        thread.setDaemon(true);
        thread.start();
    }

    private static void listen(BiConsumer<String, String> heard, BooleanSupplier needName) {
        System.setProperty("jna.encoding", "UTF-8"); // русские буквы для Vosk
        File folder = new File("model-ru");
        if (!folder.isDirectory()) {
            folder = new File("../model-ru"); // если запустили из папки src
        }
        if (!folder.isDirectory()) {
            System.err.println("Голос выключен: нет папки model-ru");
            return;
        }
        AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
        try {
            LibVosk.setLogLevel(LogLevel.WARNINGS);
            try (Model model = new Model(folder.getPath());
                 Recognizer recognizer = new Recognizer(model, RATE, WORDS);
                 Recognizer free = new Recognizer(model, RATE); // любые слова: для названий
                 TargetDataLine mic = AudioSystem.getTargetDataLine(format)) {
                mic.open(format);
                mic.start();
                System.out.println("Лана слушает");
                byte[] buffer = new byte[4000]; // восьмая часть секунды
                ByteArrayOutputStream sound = new ByteArrayOutputStream(); // текущая фраза
                while (true) {
                    int count = mic.read(buffer, 0, buffer.length);
                    sound.write(buffer, 0, count);
                    // true = человек договорил фразу
                    if (count > 0 && recognizer.acceptWaveForm(buffer, count)) {
                        String text = textOf(recognizer.getResult());
                        if (!text.isBlank()) {
                            String words = "";
                            if (text.contains("открой") || needName.getAsBoolean()) {
                                byte[] phrase = sound.toByteArray(); // распознаём ту же фразу заново
                                free.acceptWaveForm(phrase, phrase.length);
                                words = textOf(free.getFinalResult());
                            }
                            System.out.println("Услышала: " + text + (words.isEmpty() ? "" : " / " + words));
                            String all = words;
                            SwingUtilities.invokeLater(() -> heard.accept(text, all));
                        }
                        sound.reset();
                    } else if (sound.size() > 640_000) {
                        sound.reset(); // больше 20 секунд не храним
                    }
                }
            }
        } catch (Throwable e) { // нет микрофона или библиотеки: Лана живёт дальше без голоса
            System.err.println("Голос выключен: " + e);
        }
    }
}
