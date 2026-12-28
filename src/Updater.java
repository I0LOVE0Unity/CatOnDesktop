import javax.swing.*;
import java.awt.Desktop;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;

// Проверяет при запуске, не вышла ли новая версия Ланы
public class Updater {

    // Номер этой версии: перед каждым новым выпуском увеличивай на 1
    private static final double VERSION = 1.0f;

    // Впиши свои адреса
    private static final String VERSION_URL =
            "https://raw.githubusercontent.com/I0LOVE0Unity/LanaVersion/main/version.txt";
    private static final String SHOP_URL = "https://boosty.to/klem196/posts/5b489e7f-b064-4d92-a848-05e5f1d11389?share=post_link";

    // В отдельном потоке, чтобы Лана не замирала, пока ждёт интернет
    public static void checkInBackground() {
        Thread thread = new Thread(Updater::check);
        thread.setDaemon(true);
        thread.start();
    }

    private static void check() {
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(VERSION_URL).toURL().openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            double latest;
            try (InputStream in = connection.getInputStream()) {
                latest = Double.parseDouble(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
            }
            System.out.println("На сайте: " + latest + ", у меня: " + VERSION);
            if (latest > VERSION) {
                SwingUtilities.invokeLater(Updater::offer);
            }
        } catch (Exception e) {
            // Нет интернета: просто работаем дальше
            System.err.println("Не удалось проверить обновления: " + e);
        }
    }

    private static void offer() {
        LanaDialog.show("<html><center><b>Вышла новая версия Ланы</b><br>"
                + "Открыть страницу?</center></html>", Updater::openShop);
    }

    private static void openShop() {
        try {
            Desktop.getDesktop().browse(URI.create(SHOP_URL));
        } catch (Exception e) {
            System.err.println("Не удалось открыть страницу: " + e);
        }
    }
}