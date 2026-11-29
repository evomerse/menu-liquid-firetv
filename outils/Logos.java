import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Dessine les vignettes des applis qui n'ont pas de bannière TV (396x241), puis un aperçu.
 * Usage : java Logos.java dossier_des_vignettes dossier_apercu [capture_mes_applis.png]
 */
public class Logos {
    static final int W = 396, H = 241, SCALE = 3;
    /** Les applis déjà présentes sur le stick, puis celles qu'on installe souvent. */
    static final String[] NAMES = {"appstore", "silk", "photos", "kids", "imdb", "imdbtv", "downloads",
            "jellyfin", "smarttube", "vlc", "youtube", "netflix", "kodi", "plex", "disney", "twitch",
            "spotify", "tailscale"};
    static final String[] LABELS = {"Appstore", "Navigateur Silk", "Amazon Photos", "Amazon Kids", "IMDb",
            "IMDb TV", "Téléchargements", "Jellyfin", "SmartTube", "VLC", "YouTube", "Netflix", "Kodi",
            "Plex", "Disney+", "Twitch", "Spotify", "Tailscale"};

    public static void main(String[] args) throws Exception {
        File tiles = new File(args[0]), preview = new File(args[1]);
        tiles.mkdirs();
        preview.mkdirs();
        BufferedImage[] made = new BufferedImage[NAMES.length];
        for (int i = 0; i < NAMES.length; i++) {
            made[i] = tile(NAMES[i]);
            ImageIO.write(made[i], "png", new File(tiles, "tile_" + NAMES[i] + ".png"));
        }
        sheet(made, new File(preview, "logos.png"));
        System.out.println(NAMES.length + " vignettes dessinées");
    }

    static Graphics2D pen(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    static BufferedImage tile(String name) {
        BufferedImage big = new BufferedImage(W * SCALE, H * SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = pen(big);
        g.scale(SCALE, SCALE);
        switch (name) {
            case "appstore":
                background(g, 0xFFB21A, 0xF0620A);
                g.setColor(Color.WHITE);
                text(g, "appstore", "Segoe UI", Font.BOLD, 76, 198, 105);
                smile(g, 198, 156, 168);
                break;
            case "silk":
                background(g, 0x12C2B0, 0x0B4F9C);
                g.setColor(Color.WHITE);
                globe(g, 120, 120, 50);
                text(g, "Silk", "Segoe UI", Font.BOLD, 90, 266, 116);
                break;
            case "photos":
                background(g, 0x3FD0FF, 0x1B5FD8);
                g.setColor(Color.WHITE);
                picture(g, 88, 121);
                text(g, "photos", "Segoe UI", Font.BOLD, 62, 254, 122);
                break;
            case "kids":
                background(g, 0x8A55FF, 0xFF4F9A);
                dot(g, 52, 54, 15, 0xFFD23F);
                dot(g, 338, 62, 10, 0x4DF0C0);
                dot(g, 350, 198, 15, 0x4FD3FF);
                dot(g, 42, 180, 9, 0xFFFFFF);
                g.setColor(Color.WHITE);
                text(g, "amazon", "Segoe UI", Font.BOLD, 34, 198, 63);
                text(g, "kids", "Segoe UI Black", Font.BOLD, 112, 198, 142);
                break;
            case "imdb":
                background(g, 0xF9D338, 0xEDB60A);
                g.setColor(new Color(0x111111));
                text(g, "IMDb", "Impact", Font.PLAIN, 138, 198, 121);
                break;
            case "imdbtv":
                background(g, 0x2A2A31, 0x08080A);
                g.setColor(new Color(0xF5C518));
                text(g, "IMDb", "Impact", Font.PLAIN, 104, 156, 121);
                g.setColor(new Color(0xF0246A));
                g.fill(new RoundRectangle2D.Float(274, 86, 78, 70, 20, 20));
                g.setColor(Color.WHITE);
                text(g, "TV", "Impact", Font.PLAIN, 52, 313, 121);
                break;
            case "jellyfin":
                background(g, 0x14163A, 0x060714);
                jellyfin(g, 80, 121);
                g.setColor(Color.WHITE);
                text(g, "Jellyfin", "Segoe UI", Font.BOLD, 56, 263, 121);
                break;
            case "smarttube":
                background(g, 0xFF5A6E, 0xB80730);
                g.setColor(Color.WHITE);
                screen(g, 76, 121, new Color(0xD3123B));
                g.setColor(Color.WHITE);
                text(g, "SmartTube", "Segoe UI", Font.BOLD, 42, 258, 121);
                break;
            case "vlc":
                background(g, 0xFFA52E, 0xEE5E00);
                cone(g, 128, 121);
                g.setColor(Color.WHITE);
                text(g, "VLC", "Segoe UI", Font.BOLD, 76, 262, 124);
                break;
            case "youtube":
                background(g, 0xFF2A2A, 0xB00000);
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Float(38, 90, 90, 62, 26, 26));
                g.setColor(new Color(0xE00000));
                triangle(g, 70, 104, 102, 121, 70, 138);
                g.setColor(Color.WHITE);
                text(g, "YouTube", "Segoe UI", Font.BOLD, 48, 261, 121);
                break;
            case "netflix":
                background(g, 0x1C1C1C, 0x000000);
                g.setColor(new Color(0xE50914));
                text(g, "NETFLIX", "Impact", Font.PLAIN, 90, 198, 121);
                break;
            case "kodi":
                background(g, 0x22C1F1, 0x0A5F8F);
                g.setColor(Color.WHITE);
                for (int[] d : new int[][] {{118, 87}, {84, 121}, {152, 121}, {118, 155}}) {
                    diamond(g, d[0], d[1], 29);
                }
                text(g, "Kodi", "Segoe UI", Font.BOLD, 76, 274, 118);
                break;
            case "plex":
                background(g, 0x34363B, 0x111214);
                g.setColor(Color.WHITE);
                text(g, "plex", "Segoe UI", Font.BOLD, 100, 172, 126);
                g.setColor(new Color(0xE5A00D));
                triangle(g, 282, 90, 322, 121, 282, 152);
                break;
            case "disney":
                background(g, 0x1648E0, 0x030A2C);
                g.setColor(Color.WHITE);
                text(g, "Disney+", "Segoe UI", Font.BOLD, 82, 198, 121);
                break;
            case "twitch":
                background(g, 0x9D5BFF, 0x4C1A9E);
                bubble(g, 98, 121);
                g.setColor(Color.WHITE);
                text(g, "twitch", "Segoe UI", Font.BOLD, 72, 258, 118);
                break;
            case "spotify":
                background(g, 0x1ED760, 0x0B7A34);
                waves(g, 84, 121);
                g.setColor(Color.WHITE);
                text(g, "Spotify", "Segoe UI", Font.BOLD, 54, 261, 122);
                break;
            case "tailscale":
                background(g, 0x34343C, 0x101013);
                for (int row = 0; row < 3; row++) {
                    for (int col = 0; col < 3; col++) {
                        // comme le symbole : la ligne du milieu et le point du bas sont pleins
                        boolean lit = row == 1 || row == 2 && col == 1;
                        dot(g, 56 + col * 34, 87 + row * 34, 13, lit ? 0xFFFFFF : 0x6B6B75);
                    }
                }
                g.setColor(Color.WHITE);
                text(g, "Tailscale", "Segoe UI", Font.BOLD, 52, 259, 121);
                break;
            default:
                background(g, 0x3FE08A, 0x067F5C);
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(15, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D arrow = new Path2D.Float();
                arrow.moveTo(198, 58);
                arrow.lineTo(198, 142);
                arrow.moveTo(162, 110);
                arrow.lineTo(198, 146);
                arrow.lineTo(234, 110);
                arrow.moveTo(138, 156);
                arrow.lineTo(138, 180);
                arrow.lineTo(258, 180);
                arrow.lineTo(258, 156);
                g.draw(arrow);
        }
        g.dispose();
        return shrink(big, W, H);
    }

    static void background(Graphics2D g, int from, int to) {
        g.setPaint(new GradientPaint(0, 0, new Color(from), W, H, new Color(to)));
        g.fillRect(0, 0, W, H);
    }

    /** Texte centré sur ses contours réels, et non sur la ligne de base. */
    static void text(Graphics2D g, String s, String family, int style, float size, float cx, float cy) {
        Font font = new Font(family, style, 1).deriveFont(size);
        Shape outline = font.createGlyphVector(g.getFontRenderContext(), s).getOutline();
        Rectangle2D b = outline.getBounds2D();
        g.fill(AffineTransform.getTranslateInstance(cx - b.getCenterX(), cy - b.getCenterY())
                .createTransformedShape(outline));
    }

    static void smile(Graphics2D g, float cx, float y, float width) {
        g.setStroke(new BasicStroke(11, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float half = width / 2;
        Path2D p = new Path2D.Float();
        p.moveTo(cx - half, y);
        p.curveTo(cx - half * 0.4f, y + 36, cx + half * 0.4f, y + 36, cx + half, y + 3);
        p.moveTo(cx + half - 24, y - 1);
        p.lineTo(cx + half + 1, y + 2);
        p.lineTo(cx + half - 8, y + 25);
        g.draw(p);
    }

    static void globe(Graphics2D g, float cx, float cy, float r) {
        g.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
        g.draw(new Ellipse2D.Float(cx - r * 0.45f, cy - r, r * 0.9f, r * 2));
        g.draw(new Line2D.Float(cx - r, cy, cx + r, cy));
    }

    static void picture(Graphics2D g, float cx, float cy) {
        g.setStroke(new BasicStroke(9, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Float(cx - 48, cy - 42, 96, 84, 24, 24));
        Path2D hills = new Path2D.Float();
        hills.moveTo(cx - 34, cy + 26);
        hills.lineTo(cx - 9, cy - 6);
        hills.lineTo(cx + 7, cy + 13);
        hills.lineTo(cx + 17, cy + 2);
        hills.lineTo(cx + 34, cy + 26);
        hills.closePath();
        g.fill(hills);
        g.fill(new Ellipse2D.Float(cx + 8, cy - 27, 20, 20));
    }

    static void triangle(Graphics2D g, float x1, float y1, float x2, float y2, float x3, float y3) {
        Path2D p = new Path2D.Float();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        p.lineTo(x3, y3);
        p.closePath();
        g.fill(p);
    }

    static void diamond(Graphics2D g, float cx, float cy, float r) {
        Path2D p = new Path2D.Float();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r, cy);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - r, cy);
        p.closePath();
        g.fill(p);
    }

    static void jellyfin(Graphics2D g, float cx, float cy) {
        g.setPaint(new GradientPaint(cx - 55, cy - 40, new Color(0xB661D6), cx + 55, cy + 45,
                new Color(0x00B4EE)));
        g.setStroke(new BasicStroke(13, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D outer = new Path2D.Float();
        outer.moveTo(cx, cy - 50);
        outer.curveTo(cx + 18, cy - 50, cx + 66, cy + 36, cx + 52, cy + 44);
        outer.curveTo(cx + 38, cy + 53, cx - 38, cy + 53, cx - 52, cy + 44);
        outer.curveTo(cx - 66, cy + 36, cx - 18, cy - 50, cx, cy - 50);
        outer.closePath();
        g.draw(outer);
        Path2D inner = new Path2D.Float();
        inner.moveTo(cx, cy - 12);
        inner.curveTo(cx + 8, cy - 12, cx + 27, cy + 22, cx + 21, cy + 25);
        inner.curveTo(cx + 14, cy + 28, cx - 14, cy + 28, cx - 21, cy + 25);
        inner.curveTo(cx - 27, cy + 22, cx - 8, cy - 12, cx, cy - 12);
        inner.closePath();
        g.fill(inner);
    }

    static void screen(Graphics2D g, float cx, float cy, Color play) {
        g.fill(new RoundRectangle2D.Float(cx - 46, cy - 40, 92, 64, 24, 24));
        g.fill(new RoundRectangle2D.Float(cx - 28, cy + 34, 56, 9, 9, 9));
        g.setColor(play);
        triangle(g, cx - 11, cy - 25, cx + 18, cy - 8, cx - 11, cy + 9);
    }

    static void cone(Graphics2D g, float cx, float cy) {
        g.setColor(Color.WHITE);
        Path2D body = new Path2D.Float();
        body.moveTo(cx - 11, cy - 55);
        body.lineTo(cx + 11, cy - 55);
        body.lineTo(cx + 38, cy + 34);
        body.lineTo(cx - 38, cy + 34);
        body.closePath();
        g.fill(body);
        g.fill(new RoundRectangle2D.Float(cx - 55, cy + 34, 110, 20, 14, 14));
        g.setColor(new Color(0xF77A10));
        g.fill(new Rectangle2D.Float(cx - 22, cy - 28, 44, 14));
        g.fill(new Rectangle2D.Float(cx - 31, cy + 3, 62, 14));
    }

    static void bubble(Graphics2D g, float cx, float cy) {
        g.setColor(Color.WHITE);
        Path2D p = new Path2D.Float();
        p.moveTo(cx - 46, cy - 48);
        p.lineTo(cx + 46, cy - 48);
        p.lineTo(cx + 46, cy + 16);
        p.lineTo(cx + 22, cy + 40);
        p.lineTo(cx - 2, cy + 40);
        p.lineTo(cx - 24, cy + 58);
        p.lineTo(cx - 24, cy + 40);
        p.lineTo(cx - 46, cy + 40);
        p.closePath();
        g.fill(p);
        g.setColor(new Color(0x7B35E8));
        g.fill(new Rectangle2D.Float(cx - 14, cy - 24, 12, 34));
        g.fill(new Rectangle2D.Float(cx + 14, cy - 24, 12, 34));
    }

    static void waves(Graphics2D g, float cx, float cy) {
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Float(cx - 54, cy - 54, 108, 108));
        g.setColor(new Color(0x12A448));
        float[][] lines = {{36, -17, 11}, {29, 5, 10}, {23, 25, 8}};
        for (float[] l : lines) {
            g.setStroke(new BasicStroke(l[2], BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D arc = new Path2D.Float();
            arc.moveTo(cx - l[0], cy + l[1]);
            arc.quadTo(cx, cy + l[1] - 17, cx + l[0], cy + l[1] + 4);
            g.draw(arc);
        }
    }

    static void dot(Graphics2D g, float cx, float cy, float r, int rgb) {
        g.setColor(new Color(rgb));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    static BufferedImage shrink(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(in.getScaledInstance(w, h, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
        g.dispose();
        return out;
    }

    /** La même finition que sur la TV : coins arrondis, reflet en haut, liseré clair. */
    static void glossy(Graphics2D g, BufferedImage art, float x, float y, float w, float h) {
        float radius = 56 * w / 322;
        RoundRectangle2D shape = new RoundRectangle2D.Float(x, y, w, h, radius * 2, radius * 2);
        BufferedImage layer = new BufferedImage(Math.round(w), Math.round(h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D l = pen(layer);
        l.setColor(Color.WHITE);
        l.fill(new RoundRectangle2D.Float(0, 0, w, h, radius * 2, radius * 2));
        l.setComposite(AlphaComposite.SrcIn);
        l.drawImage(art, 0, 0, layer.getWidth(), layer.getHeight(), null);
        l.setComposite(AlphaComposite.SrcAtop);
        l.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 82), 0, h * 0.55f,
                new Color(255, 255, 255, 0)));
        l.fill(new Rectangle2D.Float(0, 0, w, h * 0.55f));
        l.dispose();
        g.drawImage(layer, Math.round(x), Math.round(y), null);
        g.setColor(new Color(255, 255, 255, 102));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(shape);
    }

    static void sheet(BufferedImage[] art, File file) throws Exception {
        int rows = (art.length + 3) / 4, height = 80 + rows * 340;
        BufferedImage out = new BufferedImage(1920, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = pen(out);
        g.setPaint(new GradientPaint(0, 0, new Color(0x16215C), 1920, height, new Color(0x4A1457)));
        g.fillRect(0, 0, 1920, height);
        for (int i = 0; i < art.length; i++) {
            int row = i / 4, count = Math.min(4, art.length - row * 4);
            float x = (1920 - (count * 396 + (count - 1) * 56)) / 2f + (i % 4) * 452;
            float y = 60 + row * 340;
            glossy(g, art[i], x, y, 396, 241);
            g.setColor(Color.WHITE);
            text(g, LABELS[i], "Segoe UI", Font.BOLD, 32, x + 198, y + 281);
        }
        g.dispose();
        ImageIO.write(out, "png", file);
    }
}
