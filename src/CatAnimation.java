import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

// Хранит кадры котика и решает, какой показать сейчас
public class CatAnimation {

    private static final int TICKS_PER_FRAME = 5; // меньше = быстрее перебирает лапами

    // [0] = смотрит влево (как на рисунке), [1] = вправо (зеркально)
    private final ImageIcon[][] walk = load("walk", 12);
    private final ImageIcon[][] sit = load("sit", 6);
    private final ImageIcon[][] run = load("run", 13);

    private ImageIcon[][] current = sit;
    private int ticks = 0;
    private int direction = 0;

    public ImageIcon next(boolean inAir, boolean walking, double moveX) {
        ImageIcon[][] wanted = inAir ? run : walking ? walk : sit;
        if (wanted != current) {
            current = wanted;
            ticks = 0;
        }
        if (moveX < 0) direction = 0;
        if (moveX > 0) direction = 1;

        int frame = ticks / TICKS_PER_FRAME;
        ticks++;
        if (current == sit) {
            frame = Math.min(frame, sit[0].length - 1); // сел и сидит
        } else {
            frame = frame % current[0].length;          // по кругу
        }
        return current[direction][frame];
    }

    private static ImageIcon[][] load(String name, int count) {
        ImageIcon[][] frames = new ImageIcon[2][count];
        for (int i = 0; i < count; i++) {
            File file = new File("cat/" + name + "_" + i + ".png");
            try {
                BufferedImage image = ImageIO.read(file);
                frames[0][i] = new ImageIcon(image);
                frames[1][i] = new ImageIcon(mirror(image));
            } catch (IOException e) {
                throw new RuntimeException("Не найден кадр: " + file.getAbsolutePath(), e);
            }
        }
        return frames;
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
