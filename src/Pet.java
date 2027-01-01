import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Pet {

    private static boolean dragging = false; // держишь ли ты окно мышкой
    private static boolean carried = false;  // щенка уже потащили (а не просто кликнули)
    private static Integer targetX;          // куда идёт по горизонтали (null = стоит)
    private static int fallSpeed = 0;        // скорость по вертикали (минус = летит вверх)
    private static double jumpSpeedX = 0;    // скорость вбок во время прыжка
    private static double jumpX;             // точная координата x во время прыжка
    private static boolean inAir = false;    // в прыжке или падает
    private static List<Rectangle> windows = new ArrayList<>(); // чужие окна

    private static final int GRAVITY = 1;    // насколько быстро разгоняется падение
    private static final int WALK_SPEED = 1; // скорость ходьбы
    private static final int RUN_SPEED = 4;  // скорость бега
    private static boolean running = false;  // эту прогулку он бежит
    private static int speed = 0;            // на сколько пикселей сдвинуться в этот тик
    private static int pace = 0;             // темп: растёт и падает плавно
    private static boolean halfStep = false; // шагом сдвигается через раз
    private static int speedTicks = 0;
    private static final DogAnimation dog = new DogAnimation();
    private static final Item bowl = Item.bowl();
    private static final Item ball = Item.ball();
    private static final Item[] items = {bowl, ball};
    private static Pin pin;                  // привязка к окну
    private static SideMenu menu;
    private static JButton pinButton;
    private static Brain brain;              // желания поиграть и поспать
    private static final Hunger hunger = new Hunger();
    private static StatusWindow status;      // окошко «Состояние Ланы»
    private static Fetch fetch;              // игра в мяч
    private static int dropFrom = 0;         // спрыгивает: опоры выше этой линии не считаются
    private static final Commands commands = new Commands(); // голосовые команды
    private static final ProgramOpener opener = new ProgramOpener();
    private static ListenWindow listenWindow;
    private static long nextFoodJump;
    private static boolean wasAsking; // в прошлый тик ждали ответ про программу

    public static void main(String[] args) {
        if (!SingleInstance.acquire()) {
            SwingUtilities.invokeLater(() -> LanaDialog.show("Лана уже запущена!", null));
            return;
        }
        SwingUtilities.invokeLater(Pet::createWindow);
        Updater.checkInBackground();
    }

    private static void createWindow() {
        JFrame frame = new JFrame();
        frame.setUndecorated(true);                  // без рамки (обязательно до показа окна)
        frame.setBackground(new Color(0, 0, 0, 0));  // полностью прозрачный фон
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setAlwaysOnTop(true);                  // поверх других окон

        JLabel label = new JLabel(dog.next(false, false, false, 0, 0));
        frame.setContentPane(label);

        // Перетаскивание мышкой и закрытие двойным кликом
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                brain.stop();
                fetch.interrupt();
                dropFrom = 0;
                commands.clear();  // взяли в руки: команда отменяется
                dragging = true;   // пока держим, гравитация не действует
                targetX = null;    // прогулку отменяем
                fallSpeed = 0;
                jumpSpeedX = 0;
                if (e.getClickCount() == 2) {
                    if (dog.isBusy() && onItem(frame, e.getPoint())) {
                        dog.stop();     // двойной клик по миске во время еды убирает её
                    } else {
                        System.exit(0); // двойной клик по Лане закрывает программу
                    }
                }
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                brain.hover(); // разбудили
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragging = false;
                carried = false;
                // Перетащили привязанного: переезжает на окно под ним или открепляется
                if (pin.isPinned() && SwingUtilities.isLeftMouseButton(e)) {
                    pin.pin();
                    updatePinButton();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!dragging) {
                    return; // тащат не левой кнопкой
                }
                if (dog.isBusy()) {
                    interrupt(frame); // предмет остаётся на месте
                    fetch.cancelWaiting();
                }
                carried = true;
                // Щенок висит на курсоре: ставим окно так, чтобы пасть была у стрелки
                int mouth = dog.isFacingRight() ? frame.getWidth() - DogAnimation.MOUTH_X : DogAnimation.MOUTH_X;
                frame.setLocation(e.getXOnScreen() - mouth, e.getYOnScreen() - DogAnimation.MOUTH_Y);
            }
        };
        pin = new Pin(frame);
        brain = new Brain(frame, dog);
        fetch = new Fetch(frame, dog, ball);
        label.addMouseListener(mouse);
        label.addMouseMotionListener(mouse);

        frame.pack();                       // размер окна = размер картинки
        frame.setLocationRelativeTo(null);  // по центру экрана
        frame.setVisible(true);
        menu = new SideMenu();
        menu.add("Выдать миску", () -> give(bowl, frame));
        menu.add("Выдать мяч", () -> give(ball, frame));
        pinButton = menu.add("Закрепить на окне", Pet::togglePin);
        status = new StatusWindow();
        menu.add("Состояние Ланы", status::toggle);
        menu.show();
        startWandering(frame, label);
        listenWindow = new ListenWindow();
        VoiceControl.start((text, words) -> obey(text, words, frame), opener::needsName);
    }

    // Услышала фразу. words = та же фраза без ограничения словаря
    private static void obey(String text, String words, JFrame frame) {
        if (opener.needsName() && commands.isListening() && !text.contains("отмена")) {
            String name = words.replace("лана", "").replace("открой", "").trim();
            if (!name.isEmpty()) {
                commands.stopListening();
                commands.clear();
                commands.set(Commands.Order.SIT, 20);
                opener.search(name);
            }
            return;
        }
        Commands.Order order = commands.parse(text);
        if (order == null || dragging) {
            return;
        }
        if (order == Commands.Order.YES || order == Commands.Order.NO) {
            if (opener.isAsking()) {
                if (order == Commands.Order.YES) opener.yes(); else opener.no();
            }
            return;
        }
        if (dog.isBusy()) {
            interrupt(frame); // отрывается от миски
            fetch.cancelWaiting();
        }
        fetch.interrupt();
        brain.wake();
        targetX = null;
        commands.clear();
        opener.cancel();

        switch (order) {
            case LISTEN -> commands.set(order, 20);
            case SIT -> commands.set(order, 20);
            case LIE -> commands.set(order, 30);
            case STAY -> commands.set(order, 10);
            case COME -> commands.set(order, 15);
            case SLEEP -> brain.sleep();
            case BARK -> dog.react("bark", 2000);
            case WALK -> {
                Rectangle screen = getWorkArea();
                targetX = screen.x + new Random().nextInt(Math.max(1, screen.width - frame.getWidth()));
                running = true;
            }
            // Сама предмет не достаёт: ждёт, пока он появится на экране
            case BALL -> commands.set(Commands.Order.WAIT_BALL, 20);
            case FOOD -> commands.set(Commands.Order.WAIT_FOOD, 20);
            case OPEN -> {
                commands.set(Commands.Order.SIT, 20);
                int at = words.indexOf("открой");
                String name = at < 0 ? "" : words.substring(at + "открой".length()).trim();
                if (name.isEmpty()) opener.askName(); else opener.search(name);
            }
            default -> { }
        }
    }

    // Выполняет команду, вызывается каждый тик
    private static void followOrder(JFrame frame) {
        Commands.Order order = commands.current();
        dog.order = null;
        if (order == Commands.Order.NONE) {
            return;
        }
        brain.stop(); // пока слушается, не охотится
        targetX = null;
        PointerInfo info = MouseInfo.getPointerInfo();
        Point cursor = info == null ? null : info.getLocation();
        if (cursor != null && order != Commands.Order.COME) {
            dog.face(cursor.x > frame.getX() + frame.getWidth() / 2); // смотрит на тебя
        }
        switch (order) {
            case LISTEN -> dog.order = commands.age() < 600 ? "surprise" : "sit";
            case SIT -> dog.order = "sit";
            case LIE -> dog.order = "lie";
            case STAY -> dog.order = "stand";
            case COME -> come(frame, cursor);
            case WAIT_BALL -> {
                dog.order = "sit";
                if (ball.isVisible()) {
                    commands.clear();
                    dog.order = null;
                    brain.calm();
                    fetch.begin();
                }
            }
            case WAIT_FOOD -> {
                if (bowl.isVisible()) goEat(frame); else dog.order = "sit";
            }
            default -> { }
        }
    }

    // Идёт к миске, которая уже стоит на экране
    private static void goEat(JFrame frame) {
        commands.set(Commands.Order.WAIT_FOOD, 15); // пока миска есть, не сдаётся
        if (inAir || bowl.isDragging()) {
            return;
        }
        Rectangle b = bowl.getBounds();
        if (b.intersects(frame.getBounds())) {
            commands.clear();
            connect(frame, bowl);
            return;
        }
        if (pin.isPinned()) {
            pin.unpin();
            updatePinButton();
        }
        Rectangle screen = getWorkArea();
        int x = Math.max(screen.x, Math.min(b.x + b.width / 2 - frame.getWidth() / 2,
                screen.x + screen.width - frame.getWidth()));
        int below = b.y + b.height - (frame.getY() + frame.getHeight()); // минус = миска выше
        long now = System.currentTimeMillis();
        if (below < -30 && now >= nextFoodJump) {
            nextFoodJump = now + 1500;
            jump(frame, new Point(x, b.y + b.height - frame.getHeight()));
        } else {
            if (below > 30 && Math.abs(x - frame.getX()) < 40) {
                dropFrom = frame.getY() + frame.getHeight() + 1;
            }
            targetX = x;
            running = true;
        }
    }

    // Окошко слева снизу и восклицательный знак
    private static void updateListenWindow(JFrame frame) {
        Commands.Order order = commands.current();
        boolean noBall = order == Commands.Order.WAIT_BALL && !ball.isVisible();
        boolean noFood = order == Commands.Order.WAIT_FOOD && !bowl.isVisible();
        // Лана сама задала вопрос: 20 секунд ждёт ответ без имени
        boolean asking = opener.needsName() || opener.isAsking();
        if (asking && !wasAsking) {
            commands.keepListening();
        } else if (asking && !commands.isListening()) {
            opener.cancel(); // не ответили
        }
        wasAsking = asking;

        String message = noBall ? "Нет мяча!" : noFood ? "Нет миски!"
                : opener.status() != null ? opener.status()
                : commands.isListening() ? "Лана слушает" : null;
        listenWindow.show(message);
        listenWindow.mark(noBall || noFood, frame.getBounds());
    }

    // Бежит к курсору, а добежав, садится
    private static void come(JFrame frame, Point cursor) {
        if (cursor == null) {
            commands.clear();
            return;
        }
        if (pin.isPinned()) {
            pin.unpin();
            updatePinButton();
        }
        Rectangle screen = getWorkArea();
        int x = Math.max(screen.x, Math.min(cursor.x - frame.getWidth() / 2,
                screen.x + screen.width - frame.getWidth()));
        boolean close = Math.abs(x - frame.getX()) <= 6;
        // Курсор ниже окна, на котором она стоит: спрыгивает
        if (!inAir && cursor.y > frame.getY() + frame.getHeight() + 30
                && Math.abs(x - frame.getX()) < 40) {
            dropFrom = frame.getY() + frame.getHeight() + 1;
        }
        if (close && !inAir) {
            commands.set(Commands.Order.SIT, 5);
            dog.order = "sit";
        } else {
            targetX = x;
            running = true;
        }
    }

    private static void startWandering(JFrame frame, JLabel label) {
        Random random = new Random();

        // Пять раз в секунду обновляет список окон: их могли подвинуть или закрыть
        new Timer(200, e -> windows = DesktopWindows.find()).start();

        // Раз в 2 секунды решает: прогуляться, прыгнуть на окно или постоять
        new Timer(2000, e -> {
            if (dragging || inAir || targetX != null || dog.isBusy() || dog.isReacting() || brain.isActive() || fetch.isBusy()
                    || commands.isActive()) {
                return;
            }
            int dice = random.nextInt(100);
            if (dice < 30) {
                Rectangle screen = getWorkArea();
                targetX = screen.x + random.nextInt(Math.max(1, screen.width - frame.getWidth()));
                running = random.nextInt(100) < 35; // примерно каждая третья прогулка бегом
            } else if (dice < 50 && !pin.isPinned()) {
                jumpToRandomWindow(frame, random);
            } else if (dice >= 90) {
                dog.react("bark", 2000); // иногда просто лает
            }
        }).start();

        // Примерно 60 раз в секунду двигает питомца
        new Timer(16, e -> {
            boolean wasBusy = fetch.isBusy();
            if (!dragging) {
                fetch.update(inAir, getWorkArea());
            }
            if (fetch.isBusy()) {
                playBall(frame);
            } else {
                if (wasBusy) {
                    targetX = null; // мяч отдан: дальше бежать незачем
                }
                if (!commands.isActive()) {
                    brain.update(dragging, inAir);
                    if (brain.isActive()) {
                        targetX = null;
                    }
                }
            }
            followOrder(frame);
            updateListenWindow(frame);
            updateSpeed(frame);
            int before = frame.getX();
            if (!dragging && !brain.holdsDog()) {
                if (!brain.isHunting() && pin.follow(targetX, speed, getWorkArea())) {
                    // Сидит на окне: гравитация не нужна
                    inAir = false;
                    fallSpeed = 0;
                    jumpSpeedX = 0;
                    if (targetX != null && Math.abs(targetX - frame.getX()) <= speed
                            || pin.isAttached() && speed > 0 && frame.getX() == before) {
                        targetX = null; // дошёл или упёрся в край окна
                    }
                } else {
                    move(frame);
                }
            }
            if (!pin.isPinned()) {
                updatePinButton(); // окно могли закрыть
            }
            updateItems(frame);
            hunger.update(dog.item() == bowl);
            status.update(brain.wantPlay(), hunger.value());
            // Куда движемся по горизонтали: от этого зависит, в какую сторону смотрит щенок
            double moveX = inAir ? jumpSpeedX : targetX != null ? targetX - frame.getX() : 0;
            dog.swing(carried, frame.getX(), frame.getY());
            label.setIcon(dog.next(carried, inAir, targetX != null, moveX, speed));
        }).start();
    }

    // Выполняет то, что нужно для игры в мяч
    private static void playBall(JFrame frame) {
        brain.calm(); // не охотится и не спит
        if (pin.isPinned()) {
            pin.unpin();      // за мячом надо уходить с окна
        }
        targetX = fetch.walkTo;
        running = true;
        if (fetch.jumpTo != null) {
            jump(frame, fetch.jumpTo);
        }
        if (fetch.hopDown && !inAir) {
            dropFrom = frame.getY() + frame.getHeight() + 1;
        }
    }

    // Плавный разгон и торможение перед целью
    private static void updateSpeed(JFrame frame) {
        if (targetX == null) {
            speed = 0;
            pace = 0;
            speedTicks = 0;
            return;
        }
        int top = running ? RUN_SPEED : WALK_SPEED;
        if (Math.abs(targetX - frame.getX()) < 40) {
            top = WALK_SPEED; // подбегая, переходит на шаг
        }
        if (pace == 0 || pace > top && speedTicks >= 8) {
            pace = pace == 0 ? 1 : pace - 1;
            speedTicks = 0;
        } else if (pace < top && speedTicks >= 12) {
            pace++;
            speedTicks = 0;
        }
        speedTicks++;
        halfStep = !halfStep;
        speed = pace > 1 ? pace : halfStep ? 1 : 0;
    }

    private static void togglePin() {
        if (pin.isPinned()) {
            pin.unpin();
        } else if (!pin.pin()) {
            menu.rename(pinButton, "Поставь щенка на окно");
            Timer back = new Timer(2000, e -> menu.rename(pinButton, "Закрепить на окне"));
            back.setRepeats(false);
            back.start();
            return;
        }
        updatePinButton();
    }

    private static void updatePinButton() {
        String text = pin.isPinned() ? "Открепить" : "Закрепить на окне";
        // Подсказку «Поставь щенка на окно» не затираем: её уберёт свой таймер
        boolean hint = pinButton.getText().startsWith("Поставь") && !pin.isPinned();
        if (!pinButton.getText().equals(text) && !hint) {
            menu.rename(pinButton, text);
        }
    }

    // Кнопка меню: кладёт предмет сбоку от щенка
    private static void give(Item item, JFrame frame) {
        if (dog.item() == item || item == ball && fetch.isCarrying()) {
            return; // щенок уже занят этим предметом
        }
        if (item == ball) {
            brain.calm(); // мяч успокаивает
        } else {
            brain.stop();
        }
        Rectangle screen = getWorkArea();
        int x = frame.getX() - item.width - 60;
        if (x < screen.x) {
            x = frame.getX() + frame.getWidth() + 60;
        }
        item.show(x, frame.getY() + frame.getHeight() - item.height);
        if (item == ball) {
            fetch.begin();
        }
    }

    // Попал ли клик по предмету, нарисованному в окне щенка
    private static boolean onItem(JFrame frame, Point click) {
        Item item = dog.item();
        Rectangle area = new Rectangle(offset(frame, item, dog.isFacingRight()),
                frame.getHeight() - item.height, item.width, item.height);
        area.grow(6, 6); // небольшой запас, чтобы легче было попасть
        return area.contains(click);
    }

    // Щенка оторвали: предмет снова появляется там, где был нарисован
    private static void interrupt(JFrame frame) {
        Item item = dog.item();
        dog.stop();
        item.show(frame.getX() + offset(frame, item, dog.isFacingRight()),
                frame.getY() + frame.getHeight() - item.height);
    }

    // Где внутри окна щенка нарисован предмет
    private static int offset(JFrame frame, Item item, boolean faceRight) {
        return faceRight ? frame.getWidth() - item.xInFrame - item.width : item.xInFrame;
    }

    private static void updateItems(JFrame frame) {
        if (dog.isBusy() && inAir) {
            interrupt(frame); // например, закрыли окно под щенком
        }
        for (Item item : items) {
            if (!item.isVisible() || item.isDragging()) {
                continue;
            }
            // Мяч прыгает, и щенок берёт его сам (см. Fetch)
            if (item == ball) {
                int dogHeight = frame.getHeight();
                ball.bounce((centerX, bottom) -> findGround(centerX, bottom, dogHeight), GRAVITY, getWorkArea());
                continue;
            }
            Rectangle b = item.getBounds();
            // Высота щенка, а не предмета: ложится только туда, где щенок поместится
            item.fall(findGround(b.x + b.width / 2, b.y + b.height, frame.getHeight()), GRAVITY);

            if (!dog.isBusy() && !dragging && !inAir && !brain.holdsDog() && !fetch.isBusy()
                    && !commands.isActive()
                    && item.getBounds().intersects(frame.getBounds())) {
                connect(frame, item);
            }
        }
    }

    // Предмет коснулся щенка: прячем его окно, дальше он нарисован в кадрах
    private static void connect(JFrame frame, Item item) {
        Rectangle b = item.getBounds();
        int bottom = b.y + b.height;
        boolean faceRight = b.x + b.width / 2 > frame.getX() + frame.getWidth() / 2;

        if (pin.isAttached()) {
            // Привязанный щенок не сходит с места, предмет сам прыгает к нему
            brain.stop();
            item.hide();
            dog.start(item, faceRight);
            return;
        }

        // Подвигаем щенка так, чтобы нарисованный предмет совпал с настоящим
        int x = b.x - offset(frame, item, faceRight);
        if (!canStand(frame, x, bottom)) {
            faceRight = !faceRight; // с этой стороны край: заходим с другой
            x = b.x - offset(frame, item, faceRight);
            if (!canStand(frame, x, bottom)) {
                return;
            }
        }

        targetX = null;
        frame.setLocation(x, bottom - frame.getHeight());
        item.hide();
        brain.stop();
        dog.start(item, faceRight);
    }

    private static boolean canStand(JFrame frame, int x, int bottom) {
        Rectangle screen = getWorkArea();
        return x >= screen.x && x + frame.getWidth() <= screen.x + screen.width
                && findGround(x + frame.getWidth() / 2, bottom, frame.getHeight()) == bottom;
    }

    private static void move(JFrame frame) {
        Rectangle screen = getWorkArea();
        int x = frame.getX();
        int y = frame.getY();
        int feet = y + frame.getHeight(); // нижний край питомца

        // Опора под ногами
        int ground = findGround(x + frame.getWidth() / 2, Math.max(feet, dropFrom), frame.getHeight());

        if (fallSpeed < 0 || feet < ground) {
            // В воздухе
            if (!inAir) {
                inAir = true;
                jumpX = x;
                targetX = null;
            }
            fallSpeed += GRAVITY;
            jumpX += jumpSpeedX;
            x = (int) Math.round(jumpX);
            y += fallSpeed;
            if (fallSpeed > 0) {
                y = Math.min(y, ground - frame.getHeight()); // приземление
            }
        } else {
            // Стоим на окне или на панели задач
            y = ground - frame.getHeight();
            fallSpeed = 0;
            jumpSpeedX = 0;
            inAir = false;
            if (feet >= dropFrom) {
                dropFrom = 0; // спрыгнул и приземлился
            }

            if (targetX != null) {
                if (Math.abs(targetX - x) <= speed) {
                    x = targetX;
                    targetX = null;
                } else {
                    x += targetX > x ? speed : -speed;
                }
            }
        }

        x = Math.max(screen.x, Math.min(x, screen.x + screen.width - frame.getWidth()));
        frame.setLocation(x, y);
    }

    // Ближайшая опора под ногами: верх какого-то окна или панель задач
    private static int findGround(int centerX, int feet, int height) {
        Rectangle screen = getWorkArea();
        int ground = screen.y + screen.height;
        for (int i = 0; i < windows.size(); i++) {
            Rectangle w = windows.get(i);
            boolean under = centerX >= w.x && centerX < w.x + w.width && w.y >= feet;
            boolean roomAbove = w.y - height >= screen.y;
            if (under && roomAbove && w.y < ground && !isCovered(i, centerX)) {
                ground = w.y;
            }
        }
        return ground;
    }

    // Закрыт ли верх окна номер i другим окном, лежащим выше
    private static boolean isCovered(int i, int x) {
        int top = windows.get(i).y;
        for (int j = 0; j < i; j++) {
            if (windows.get(j).contains(x, top)) {
                return true;
            }
        }
        return false;
    }

    private static void jumpToRandomWindow(JFrame frame, Random random) {
        Rectangle screen = getWorkArea();
        List<Point> spots = new ArrayList<>(); // куда можно приземлиться
        for (int i = 0; i < windows.size(); i++) {
            Rectangle w = windows.get(i);
            int center = w.x + w.width / 2;
            boolean onScreen = center > screen.x && center < screen.x + screen.width;
            boolean roomAbove = w.y - frame.getHeight() >= screen.y;
            if (onScreen && roomAbove && w.y < screen.y + screen.height && !isCovered(i, center)) {
                spots.add(new Point(center - frame.getWidth() / 2, w.y - frame.getHeight()));
            }
        }
        if (!spots.isEmpty()) {
            jump(frame, spots.get(random.nextInt(spots.size())));
        }
    }

    // Прыжок по дуге в точку spot (левый верхний угол окна щенка)
    private static void jump(JFrame frame, Point spot) {
        // Верхняя точка прыжка на 60 пикселей выше старта и цели
        int peak = Math.min(frame.getY(), spot.y) - 60;
        int up = (int) Math.ceil(Math.sqrt(2.0 * GRAVITY * (frame.getY() - peak)));
        double time = (double) up / GRAVITY + Math.sqrt(2.0 * (spot.y - peak) / GRAVITY);

        fallSpeed = -up;
        jumpSpeedX = (spot.x - frame.getX()) / time;
        jumpX = frame.getX();
        inAir = true;
    }

    // Экран без панели задач
    private static Rectangle getWorkArea() {
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    }
}