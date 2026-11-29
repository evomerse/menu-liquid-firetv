import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint.CycleMethod;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Iterator;
import java.util.Random;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Dessine le fond (960x540) et sa copie floutée et teintée (480x270) qui imite le verre. */
public class Fond {
    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "res/drawable-nodpi");
        out.mkdirs();

        BufferedImage base = layer();
        Graphics2D g = pen(base);
        g.setPaint(new java.awt.LinearGradientPaint(0, 0, 1920, 1080,
                new float[] {0f, 0.55f, 1f},
                new Color[] {hex(0x0B1448), hex(0x2A1266), hex(0x5A0F5E)}));
        g.fillRect(0, 0, 1920, 1080);
        orb(g, 260, 180, 640, 0x2F5BFF, 0.90f);
        orb(g, 1500, 120, 580, 0x8B3DFF, 0.90f);
        orb(g, 1750, 760, 660, 0xFF3D8B, 0.90f);
        orb(g, 180, 990, 600, 0x00C2E0, 0.80f);
        orb(g, 1010, 900, 520, 0xFF8A5B, 0.80f);
        g.dispose();

        Path2D low = new Path2D.Double();
        low.moveTo(-40, 760);
        low.curveTo(300, 560, 560, 990, 920, 800);
        low.curveTo(1280, 610, 1380, 320, 1960, 400);
        low.lineTo(1960, 560);
        low.curveTo(1470, 520, 1360, 800, 1010, 960);
        low.curveTo(620, 1130, 330, 790, -40, 960);
        low.closePath();
        wave(base, low, 0x35E0FF, 0xFF4FA3, 0.75f, 3);

        Path2D high = new Path2D.Double();
        high.moveTo(700, -40);
        high.curveTo(760, 260, 1060, 420, 1340, 330);
        high.curveTo(1620, 240, 1700, 20, 1960, -40);
        high.lineTo(1960, 90);
        high.curveTo(1760, 160, 1660, 420, 1360, 500);
        high.curveTo(1000, 590, 640, 330, 590, -40);
        high.closePath();
        wave(base, high, 0x7C5CFF, 0xFF9BD2, 0.60f, 6);

        g = pen(base);
        bubble(g, 1196, 150, 230, 0xFFC7E8, 0x7A3BFF);
        bubble(g, 1690, 560, 300, 0xFFB36B, 0xFF2D7A);
        bubble(g, -70, 700, 300, 0x7CF3FF, 0x2453FF);
        g.dispose();

        save(noise(base, 2), new File(out, "wallpaper.jpg"));

        BufferedImage small = resize(base, 480, 270);
        for (int i = 0; i < 3; i++) small = boxBlur(small, 11);
        Graphics2D s = small.createGraphics();
        s.setColor(new Color(0x14, 0x10, 0x3C, 102)); // voile sombre 40 %
        s.fillRect(0, 0, 480, 270);
        s.dispose();
        save(noise(small, 2), new File(out, "wallpaper_blur.jpg"));
        System.out.println("Fonds écrits dans " + out.getPath());
    }

    static Color hex(int rgb) {
        return new Color(rgb);
    }

    static Color hex(int rgb, float a) {
        return new Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, Math.round(a * 255));
    }

    static BufferedImage layer() {
        return new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
    }

    /** Dessine en coordonnées 1920x1080 sur l'image 960x540. */
    static Graphics2D pen(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        g.scale(0.5, 0.5);
        return g;
    }

    static void orb(Graphics2D g, float cx, float cy, float r, int rgb, float a) {
        g.setPaint(new RadialGradientPaint(cx, cy, r, new float[] {0f, 0.5f, 1f},
                new Color[] {hex(rgb, a), hex(rgb, a * 0.45f), hex(rgb, 0f)}, CycleMethod.NO_CYCLE));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    static void wave(BufferedImage base, Path2D path, int from, int to, float alpha, int radius) {
        BufferedImage l = layer();
        Graphics2D g = pen(l);
        g.setPaint(new GradientPaint(0, 0, hex(from), 1920, 1080, hex(to)));
        g.fill(path);
        g.dispose();
        for (int i = 0; i < 2; i++) l = boxBlur(l, radius);
        Graphics2D b = base.createGraphics();
        b.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        b.drawImage(l, 0, 0, null);
        b.dispose();
    }

    static void bubble(Graphics2D g, float x, float y, float d, int from, int to) {
        orb(g, x + d / 2, y + d * 0.62f, d * 0.78f, 0x14004A, 0.35f);
        g.setPaint(new GradientPaint(x, y, hex(from), x + d, y + d, hex(to)));
        Ellipse2D e = new Ellipse2D.Float(x, y, d, d);
        g.fill(e);
        g.setPaint(new GradientPaint(x, y, hex(0xFFFFFF, 0.8f), x + d * 0.55f, y + d * 0.55f, hex(0xFFFFFF, 0f)));
        g.setStroke(new java.awt.BasicStroke(5));
        g.draw(new Ellipse2D.Float(x + 3, y + 3, d - 6, d - 6));
    }

    static BufferedImage resize(BufferedImage in, int w, int h) {
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return o;
    }

    /** Flou par moyenne glissante, horizontal puis vertical, bords répétés (alpha prémultiplié). */
    static BufferedImage boxBlur(BufferedImage in, int r) {
        int w = in.getWidth(), h = in.getHeight();
        int[] px = in.getRGB(0, 0, w, h, null, 0, w);
        float[][] c = new float[4][w * h];
        for (int i = 0; i < px.length; i++) {
            float a = (px[i] >>> 24) / 255f;
            c[0][i] = a;
            c[1][i] = ((px[i] >> 16) & 255) * a;
            c[2][i] = ((px[i] >> 8) & 255) * a;
            c[3][i] = (px[i] & 255) * a;
        }
        for (int k = 0; k < 4; k++) {
            c[k] = pass(c[k], w, h, r, true);
            c[k] = pass(c[k], w, h, r, false);
        }
        for (int i = 0; i < px.length; i++) {
            float a = c[0][i];
            int ai = clamp(Math.round(a * 255));
            int rr = a > 0 ? clamp(Math.round(c[1][i] / a)) : 0;
            int gg = a > 0 ? clamp(Math.round(c[2][i] / a)) : 0;
            int bb = a > 0 ? clamp(Math.round(c[3][i] / a)) : 0;
            px[i] = (ai << 24) | (rr << 16) | (gg << 8) | bb;
        }
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        o.setRGB(0, 0, w, h, px, 0, w);
        return o;
    }

    static float[] pass(float[] in, int w, int h, int r, boolean horizontal) {
        float[] out = new float[in.length];
        int lines = horizontal ? h : w, len = horizontal ? w : h;
        for (int l = 0; l < lines; l++) {
            float sum = 0;
            for (int i = -r; i <= r; i++) sum += in[index(l, Math.max(0, Math.min(len - 1, i)), w, horizontal)];
            for (int i = 0; i < len; i++) {
                out[index(l, i, w, horizontal)] = sum / (2 * r + 1);
                sum += in[index(l, Math.min(len - 1, i + r + 1), w, horizontal)]
                        - in[index(l, Math.max(0, i - r), w, horizontal)];
            }
        }
        return out;
    }

    static int index(int line, int i, int w, boolean horizontal) {
        return horizontal ? line * w + i : i * w + line;
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** Un grain très léger évite les bandes visibles dans les dégradés. */
    static BufferedImage noise(BufferedImage in, int amount) {
        Random random = new Random(7);
        BufferedImage o = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < in.getHeight(); y++) {
            for (int x = 0; x < in.getWidth(); x++) {
                int p = in.getRGB(x, y), n = random.nextInt(amount * 2 + 1) - amount;
                o.setRGB(x, y, (clamp(((p >> 16) & 255) + n) << 16) | (clamp(((p >> 8) & 255) + n) << 8)
                        | clamp((p & 255) + n));
            }
        }
        return o;
    }

    static void save(BufferedImage img, File file) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        ImageWriter writer = writers.next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(0.92f);
        file.delete();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(img, null, null), param);
        }
        writer.dispose();
    }
}
