package main;

import java.awt.Graphics2D;
import java.awt.Point;

/** A uniform scale expands the visible canvas to fill the display at any aspect ratio. */
public record Viewport(double scale, int logicalWidth, int logicalHeight,
                       int screenWidth, int screenHeight) {
    public Viewport {
        if (!Double.isFinite(scale) || scale <= 0 || logicalWidth <= 0 || logicalHeight <= 0
                || screenWidth <= 0 || screenHeight <= 0) {
            throw new IllegalArgumentException("Invalid viewport dimensions");
        }
    }

    public static Viewport fill(int width, int height, int minimumWidth, int minimumHeight) {
        if (width <= 0 || height <= 0 || minimumWidth <= 0 || minimumHeight <= 0) {
            throw new IllegalArgumentException("Viewport dimensions must be positive");
        }
        double scale = Math.min(width / (double) minimumWidth, height / (double) minimumHeight);
        return new Viewport(scale, Math.max(minimumWidth, (int) Math.ceil(width / scale)),
                Math.max(minimumHeight, (int) Math.ceil(height / scale)), width, height);
    }

    public void apply(Graphics2D graphics) {
        // Clip in display coordinates before rounding the logical canvas up to whole pixels.
        graphics.clipRect(0, 0, screenWidth, screenHeight);
        graphics.scale(scale, scale);
    }

    /** Use the exact display bounds, including at fractional scales and the last pixel. */
    public Point toLogical(int screenX, int screenY) {
        if (screenX < 0 || screenY < 0 || screenX >= screenWidth || screenY >= screenHeight) return null;
        return new Point(Math.min(logicalWidth - 1, (int) (screenX / scale)),
                Math.min(logicalHeight - 1, (int) (screenY / scale)));
    }
}
