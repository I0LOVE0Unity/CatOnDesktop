import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;

// Картинки берутся изнутри jar, а при запуске из VS Code из папки проекта
public class Res {
    public static BufferedImage read(String path) {
        try {
            URL url = Res.class.getResource("/" + path);
            return url != null ? ImageIO.read(url) : ImageIO.read(new File(path));
        } catch (IOException e) {
            throw new RuntimeException("Не найдена картинка: " + path, e);
        }
    }
}
