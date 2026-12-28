import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.*;

// Не даёт запустить вторую Лану
public class SingleInstance {

    // Поля static, чтобы блокировка держалась, пока программа работает
    private static FileChannel channel;
    private static FileLock lock;

    public static boolean acquire() {
        try {
            Path file = Paths.get(System.getProperty("user.home"), ".lana.lock");
            channel = FileChannel.open(file,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            lock = channel.tryLock(); // null, если файл занят другой Ланой
            return lock != null;
        } catch (IOException e) {
            System.err.println("Не удалось проверить, запущена ли Лана: " + e);
            return true; // из-за этой ошибки запуск не запрещаем
        }
    }
}
