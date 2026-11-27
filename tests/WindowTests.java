package tests;

import core.AudioManager;
import game.GameSession;
import game.GameState;
import main.GamePanel;
import main.KeyHandler;
import main.MenuLayout;
import main.Viewport;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/** Fullscreen fills each display while preserving square pixels and menu hit targets. */
public final class WindowTests {
    private static final int[][] RESOLUTIONS = {
            {1024, 768}, {1280, 720}, {1366, 768}, {1920, 1080}, {1920, 1200},
            {2560, 1440}, {3440, 1440}, {3840, 1080}, {3840, 2160},
            {1080, 1920}, {1365, 767}, {800, 600}, {640, 360}
    };

    private WindowTests() { }

    public static void run() {
        Viewport nativeSize = Viewport.fill(1024, 768, 1024, 768);
        check(nativeSize.scale() == 1 && nativeSize.logicalWidth() == 1024
                        && nativeSize.logicalHeight() == 768,
                "Native resolution should retain the original scene size");
        Viewport wide = Viewport.fill(1920, 1080, 1024, 768);
        close(wide.scale(), 1.40625);
        check(wide.logicalWidth() == 1366 && wide.logicalHeight() == 768,
                "Widescreen should reveal more world horizontally");
        Viewport portrait = Viewport.fill(1080, 1920, 1024, 768);
        check(portrait.logicalWidth() == 1024 && portrait.logicalHeight() == 1821,
                "Portrait screens should reveal more world vertically");
        for (int[] size : RESOLUTIONS) checkResolution(size[0], size[1]);
        checkPanelRendering();
        expectInvalid(() -> Viewport.fill(0, 768, 1024, 768));
        expectInvalid(() -> Viewport.fill(1024, -1, 1024, 768));
        expectInvalid(() -> Viewport.fill(1024, 768, 0, 768));
        expectInvalid(() -> new Viewport(Double.NaN, 1024, 768, 1024, 768));
        expectInvalid(() -> new Viewport(0, 1024, 768, 1024, 768));
    }

    private static void checkResolution(int width, int height) {
        Viewport viewport = Viewport.fill(width, height, GamePanel.WIDTH, GamePanel.HEIGHT);
        String resolution = width + "x" + height;
        check(viewport.screenWidth() == width && viewport.screenHeight() == height,
                "Physical viewport dimensions changed at " + resolution);
        check(viewport.logicalWidth() >= GamePanel.WIDTH && viewport.logicalHeight() >= GamePanel.HEIGHT,
                "A display cropped the baseline interface at " + resolution);
        check(viewport.toLogical(0, 0).equals(new Point(0, 0)),
                "Top-left pixel is outside the game at " + resolution);
        Point last = viewport.toLogical(width - 1, height - 1);
        check(last != null && last.x >= 0 && last.x < viewport.logicalWidth()
                        && last.y >= 0 && last.y < viewport.logicalHeight(),
                "Bottom-right pixel is outside the game at " + resolution);
        check(viewport.toLogical(-1, 0) == null && viewport.toLogical(0, -1) == null
                        && viewport.toLogical(width, height - 1) == null
                        && viewport.toLogical(width - 1, height) == null,
                "A click outside the physical panel was accepted at " + resolution);

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            viewport.apply(graphics);
            AffineTransform transform = graphics.getTransform();
            close(transform.getScaleX(), transform.getScaleY());
            close(transform.getScaleX(), viewport.scale());
            close(transform.getTranslateX(), 0);
            close(transform.getTranslateY(), 0);
            graphics.setColor(Color.MAGENTA);
            graphics.fillRect(0, 0, viewport.logicalWidth(), viewport.logicalHeight());
        } finally { graphics.dispose(); }
        for (int x = 0; x < width; x++) {
            check(image.getRGB(x, 0) == Color.MAGENTA.getRGB()
                            && image.getRGB(x, height - 1) == Color.MAGENTA.getRGB(),
                    "An unpainted horizontal border remains at " + resolution);
        }
        for (int y = 0; y < height; y++) {
            check(image.getRGB(0, y) == Color.MAGENTA.getRGB()
                            && image.getRGB(width - 1, y) == Color.MAGENTA.getRGB(),
                    "An unpainted vertical border remains at " + resolution);
        }
        image.flush();

        Point start = clickCenter(viewport, MenuLayout.startButton(viewport.logicalWidth(), viewport.logicalHeight()));
        check(MenuLayout.startButton(viewport.logicalWidth(), viewport.logicalHeight()).contains(start),
                "The start button does not match its screen position at " + resolution);
        Point back = clickCenter(viewport,
                MenuLayout.controlsBackButton(viewport.logicalWidth(), viewport.logicalHeight()));
        check(MenuLayout.controlsBackButton(viewport.logicalWidth(), viewport.logicalHeight()).contains(back),
                "The help back button does not match its screen position at " + resolution);
        var rows = MenuLayout.pauseRows(viewport.logicalWidth(), viewport.logicalHeight());
        for (int option = 0; option < rows.size(); option++) {
            Point point = clickCenter(viewport, rows.get(option));
            check(MenuLayout.pauseOptionAt(point.x, point.y, viewport.logicalWidth(), viewport.logicalHeight()) == option,
                    "Pause menu click selects the wrong row at " + resolution);
        }
    }

    private static Point clickCenter(Viewport viewport, Rectangle bounds) {
        Point point = viewport.toLogical((int) (bounds.getCenterX() * viewport.scale()),
                (int) (bounds.getCenterY() * viewport.scale()));
        check(point != null, "A visible menu control is outside the physical viewport");
        return point;
    }

    private static void checkPanelRendering() {
        Runnable check = () -> {
            try (GamePanel panel = new GamePanel(new GameSession(new AudioManager(false)))) {
                GameSession session = panel.session();
                session.setPlayerName("Screen Test");
                panel.setSize(1920, 1080);
                checkPaintedEdges(panel, "title-1920x1080", false);
                session.startNewRun();
                checkPaintedEdges(panel, "playing-1920x1080", false);
                session.pauseForFocusLoss();
                checkPaintedEdges(panel, "paused-1920x1080", false);
                session.selectPauseOption(0);
                session.activatePauseOption();
                KeyHandler input = new KeyHandler();
                input.trigger(KeyHandler.Action.INVENTORY);
                session.update(0, input);
                check(session.state() == GameState.INVENTORY, "Inventory screenshot fixture did not open");
                checkPaintedEdges(panel, "inventory-1920x1080", false);
                input.trigger(KeyHandler.Action.INVENTORY);
                session.update(0, input);
                panel.setSize(3440, 1440);
                checkPaintedEdges(panel, "playing-3440x1440", false);

                for (int[] size : new int[][]{{1920, 1080}, {1080, 1920}, {1365, 767}}) {
                    panel.setSize(size[0], size[1]);
                    checkMenuClicks(panel);
                }

                session.inventory().grant("forest-seal");
                var portal = session.level().objects().stream()
                        .filter(object -> object.spawn().id().equals("sanctuary-portal")).findFirst().orElseThrow();
                session.player().setPosition(portal.col() * GameSession.TILE_SIZE, portal.row() * GameSession.TILE_SIZE);
                session.update(.31, input);
                input.trigger(KeyHandler.Action.INTERACT);
                session.update(1.0 / 60, input);
                check(session.level().definition().id().equals("sanctuary"), "Small-map fullscreen fixture did not travel");
                panel.setSize(3840, 1080);
                checkPaintedEdges(panel, "sanctuary-3840x1080", true);
                panel.setSize(1080, 1920);
                checkPaintedEdges(panel, "sanctuary-1080x1920", true);
            }
        };
        try {
            if (SwingUtilities.isEventDispatchThread()) check.run();
            else SwingUtilities.invokeAndWait(check);
        } catch (Exception exception) {
            throw new AssertionError("GamePanel fullscreen rendering failed", exception);
        }
    }

    private static void checkMenuClicks(GamePanel panel) {
        GameSession session = panel.session();
        session.pauseForFocusLoss();
        check(session.state() == GameState.PAUSED, "Mouse fixture did not pause");
        Viewport viewport = Viewport.fill(panel.getWidth(), panel.getHeight(), GamePanel.WIDTH, GamePanel.HEIGHT);
        Rectangle help = MenuLayout.pauseRows(viewport.logicalWidth(), viewport.logicalHeight()).get(2);
        mouseAt(panel, viewport, help, MouseEvent.MOUSE_MOVED);
        check(session.pauseSelection() == 2, "Scaled mouse hover selected the wrong pause option");
        mouseAt(panel, viewport, help, MouseEvent.MOUSE_CLICKED);
        check(session.state() == GameState.CONTROLS, "Scaled mouse click missed the How to play option");
        mouseAt(panel, viewport, MenuLayout.controlsBackButton(viewport.logicalWidth(), viewport.logicalHeight()),
                MouseEvent.MOUSE_CLICKED);
        check(session.state() == GameState.PAUSED, "Scaled mouse click missed the controls back button");
        mouseAt(panel, viewport, MenuLayout.pauseRows(viewport.logicalWidth(), viewport.logicalHeight()).get(0),
                MouseEvent.MOUSE_CLICKED);
        check(session.state() == GameState.PLAYING, "Scaled mouse click missed the Resume option");
    }

    private static void mouseAt(GamePanel panel, Viewport viewport, Rectangle bounds, int type) {
        int x = (int) (bounds.getCenterX() * viewport.scale());
        int y = (int) (bounds.getCenterY() * viewport.scale());
        panel.dispatchEvent(new MouseEvent(panel, type, System.currentTimeMillis(), 0, x, y,
                type == MouseEvent.MOUSE_CLICKED ? 1 : 0, false,
                type == MouseEvent.MOUSE_CLICKED ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON));
    }

    private static void checkPaintedEdges(GamePanel panel, String captureName, boolean checkBoundaryScenery) {
        int width = panel.getWidth(), height = panel.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try { panel.paint(graphics); }
        finally { graphics.dispose(); }
        int[] painted = new int[4];
        int[] scenery = new int[4];
        int emptyWorld = new Color(16, 24, 28).getRGB();
        for (int x = 0; x < width; x++) {
            if (image.getRGB(x, 0) != Color.BLACK.getRGB()) painted[0]++;
            if (image.getRGB(x, height - 1) != Color.BLACK.getRGB()) painted[1]++;
            if (image.getRGB(x, 0) != emptyWorld) scenery[0]++;
            if (image.getRGB(x, height - 1) != emptyWorld) scenery[1]++;
        }
        for (int y = 0; y < height; y++) {
            if (image.getRGB(0, y) != Color.BLACK.getRGB()) painted[2]++;
            if (image.getRGB(width - 1, y) != Color.BLACK.getRGB()) painted[3]++;
            if (image.getRGB(0, y) != emptyWorld) scenery[2]++;
            if (image.getRGB(width - 1, y) != emptyWorld) scenery[3]++;
        }
        try {
            Path directory = Path.of("build", "screenshots");
            Files.createDirectories(directory);
            ImageIO.write(image, "png", directory.resolve("fullscreen-" + captureName + ".png").toFile());
        } catch (Exception exception) {
            throw new AssertionError("Cannot write fullscreen QA screenshot", exception);
        }
        image.flush();
        check(painted[0] > width / 4 && painted[1] > width / 4
                        && painted[2] > height / 4 && painted[3] > height / 4,
                "GamePanel left a black letterbox strip in " + captureName);
        if (checkBoundaryScenery) {
            check(scenery[0] > width / 4 && scenery[1] > width / 4
                            && scenery[2] > height / 4 && scenery[3] > height / 4,
                    "A viewport larger than the map exposed empty margins in " + captureName);
        }
    }

    public static void main(String[] args) { run(); System.out.println("Responsive fullscreen checks passed."); }
    private static void close(double value, double expected) {
        check(Math.abs(value - expected) < 0.00001, "Viewport dimension mismatch: " + value);
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private static void expectInvalid(Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid viewport should fail clearly");
    }
}
