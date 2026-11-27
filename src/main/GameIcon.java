package main;

import core.Assets;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** The same player artwork supplies sharp window and taskbar icons at different DPI settings. */
public final class GameIcon {
    private static final List<Image> IMAGES = createImages();

    private GameIcon() { }

    public static List<Image> images() { return IMAGES; }

    private static List<Image> createImages() {
        BufferedImage source = Assets.image("/icons/game-icon.png");
        List<Image> images = new ArrayList<>();
        for (int size : new int[]{16, 24, 32, 48, 64, 128, 256}) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.setComposite(AlphaComposite.Src);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                graphics.drawImage(source, 0, 0, size, size, null);
            } finally { graphics.dispose(); }
            images.add(image);
        }
        return List.copyOf(images);
    }
}
