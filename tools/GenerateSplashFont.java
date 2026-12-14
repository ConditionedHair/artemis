import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.imageio.ImageIO;

/** Optional design-time generator. The game loads the checked-in atlas, not desktop fonts. */
public final class GenerateSplashFont {
    public static void main(String[] args) throws Exception {
        Path destination = Paths.get(args.length == 0 ? "core/src/main/resources" : args[0]);
        Files.createDirectories(destination);
        BufferedImage image = new BufferedImage(1024, 512, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        StringBuilder widths = new StringBuilder();
        try {
            graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 52));
            graphics.setColor(Color.WHITE);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for (int index = 0; index < 95; index++) {
                char character = (char) (index + 32);
                if (index != 0) widths.append(' ');
                widths.append(graphics.getFontMetrics().charWidth(character));
                int x = index % 16 * 64, y = index / 16 * 80;
                graphics.setClip(x, y, 64, 80);
                graphics.drawString(String.valueOf(character), x + 2, y + 58);
            }
        } finally {
            graphics.dispose();
        }
        ImageIO.write(image, "png", destination.resolve("startup-font.png").toFile());
        Files.write(destination.resolve("startup-font-widths.txt"), (widths + "\n").getBytes(StandardCharsets.US_ASCII));
    }
}
