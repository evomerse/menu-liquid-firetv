package com.liquidhome.tv;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.Log;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Trouve les applis ouvrables et prépare leur vignette une seule fois. Dans l'ordre de préférence : un
 * logo dessiné pour ce menu (voir outils/Logos.java), la bannière TV de l'appli, sinon une vignette
 * composée automatiquement avec son icône et son nom, dans le même style.
 */
final class Apps {
    static final String AMAZON_HOME = "com.amazon.tv.launcher";
    static final String FIRE_HOME = "fire.home";
    static final String STORE = "com.amazon.venezia";
    static final int TILE_W = 396, TILE_H = 241, TILE_RADIUS = 69;

    /** Ordre proposé au premier lancement ; le reste suit par ordre alphabétique. */
    private static final List<String> FIRST = Arrays.asList(
            "com.teamsmart.videomanager.tv", "org.smarttube.stable", "org.jellyfin.androidtv",
            "org.videolan.vlc", "com.amazon.firetv.youtube", "com.amazon.firebat", STORE, "com.amazon.cloud9",
            "com.amazon.bueller.music", FIRE_HOME);

    private static final List<String> SKIP = Arrays.asList(
            AMAZON_HOME, "com.android.settings", "com.amazon.tv.settings.v2");

    /** Les vignettes pèsent plusieurs mégaoctets : on les prépare une fois pour toute la vie du processus. */
    private static List<App> cache;

    private Apps() {
    }

    static List<App> all(Context c) {
        if (cache == null) {
            Log.i("MenuLiquid", "préparation des applis");
            cache = load(c.getApplicationContext());
        }
        return cache;
    }

    /** Après une installation ou une désinstallation. */
    static void forget() {
        cache = null;
    }

    private static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, App> found = new LinkedHashMap<>();
        for (String category : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
                ActivityInfo activity = info.activityInfo;
                String pkg = activity.packageName;
                if (found.containsKey(pkg) || SKIP.contains(pkg) || pkg.equals(c.getPackageName())) {
                    continue;
                }
                Intent open = new Intent(Intent.ACTION_MAIN).addCategory(category)
                        .setClassName(pkg, activity.name);
                String label = STORE.equals(pkg) ? "Appstore" : String.valueOf(info.loadLabel(pm));
                // un logo dessiné suffit : inutile de charger les images de l'appli
                Drawable banner = null, icon = null;
                if (art(pkg) == 0) {
                    banner = activity.loadBanner(pm);
                    if (banner == null) {
                        banner = activity.applicationInfo.loadBanner(pm);
                    }
                    if (banner == null) {
                        icon = info.loadIcon(pm);
                    }
                }
                found.put(pkg, new App(pkg, label, hint(pkg), open, tile(c, pkg, label, banner, icon)));
            }
        }
        if (!found.containsKey(STORE)) {
            // La boutique n'a pas toujours d'entrée de menu : on passe par son lien Amazon.
            Intent store = new Intent(Intent.ACTION_VIEW, Uri.parse("amzn://apps/android?s=tv"));
            if (store.resolveActivity(pm) != null) {
                found.put(STORE, new App(STORE, "Appstore", hint(STORE), store,
                        tile(c, STORE, "Appstore", null, null)));
            }
        }
        Intent fire = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(AMAZON_HOME);
        found.put(FIRE_HOME, new App(FIRE_HOME, "Accueil Fire TV", "L'écran d'Amazon. Accueil pour revenir.",
                fire, tile(c, FIRE_HOME, "Accueil Fire TV", null, null)));

        List<App> apps = new ArrayList<>(found.values());
        final Collator collator = Collator.getInstance(Locale.FRANCE);
        Collections.sort(apps, new Comparator<App>() {
            @Override
            public int compare(App a, App b) {
                int x = rank(a.id), y = rank(b.id);
                return x != y ? x - y : collator.compare(a.label, b.label);
            }
        });
        return apps;
    }

    private static int rank(String id) {
        int i = FIRST.indexOf(id);
        return i < 0 ? FIRST.size() : i;
    }

    private static String hint(String pkg) {
        if (pkg.contains("smarttube") || pkg.startsWith("com.teamsmart")) {
            return "Tes vidéos YouTube, sans la publicité";
        }
        if (pkg.contains("jellyfin")) {
            return "Ta médiathèque personnelle";
        }
        if (pkg.equals("org.videolan.vlc")) {
            return "Tes films et ta musique";
        }
        if (pkg.equals(STORE)) {
            return "Installer de nouvelles applis";
        }
        if (pkg.equals("com.tailscale.ipn")) {
            return "Ton réseau privé";
        }
        return "Prêt à ouvrir";
    }

    /** Le logo dessiné pour cette appli, ou 0. */
    private static int art(String pkg) {
        switch (pkg) {
            case STORE:
                return R.drawable.tile_appstore;
            case "com.amazon.cloud9":
                return R.drawable.tile_silk;
            case "com.amazon.bueller.photos":
                return R.drawable.tile_photos;
            case "com.amazon.tahoe":
                return R.drawable.tile_kids;
            case "com.imdb.livingroom.firetv":
                return R.drawable.tile_imdb;
            case "com.amazon.imdb.tv.android.app":
                return R.drawable.tile_imdbtv;
            case "com.android.providers.downloads.ui":
                return R.drawable.tile_downloads;
            case "com.tailscale.ipn":
                return R.drawable.tile_tailscale;
            default:
                break;
        }
        // Les mêmes applis existent sous plusieurs noms de paquet. SmartTube passe avant YouTube.
        String p = pkg.toLowerCase(Locale.ROOT);
        if (p.contains("jellyfin")) {
            return R.drawable.tile_jellyfin;
        }
        if (p.contains("smarttube") || p.startsWith("com.teamsmart") || p.contains("liskovsoft")) {
            return R.drawable.tile_smarttube;
        }
        if (p.startsWith("org.videolan")) {
            return R.drawable.tile_vlc;
        }
        if (p.contains("youtube")) {
            return R.drawable.tile_youtube;
        }
        if (p.startsWith("com.netflix")) {
            return R.drawable.tile_netflix;
        }
        if (p.equals("org.xbmc.kodi")) {
            return R.drawable.tile_kodi;
        }
        if (p.startsWith("com.plexapp")) {
            return R.drawable.tile_plex;
        }
        if (p.startsWith("com.disney.disneyplus")) {
            return R.drawable.tile_disney;
        }
        if (p.startsWith("tv.twitch")) {
            return R.drawable.tile_twitch;
        }
        if (p.startsWith("com.spotify")) {
            return R.drawable.tile_spotify;
        }
        return 0;
    }

    /** La vignette finie : image, reflet en haut, coins arrondis et liseré clair. */
    private static Bitmap tile(Context c, String pkg, String label, Drawable banner, Drawable icon) {
        Bitmap layer = Bitmap.createBitmap(TILE_W, TILE_H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(layer);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        int art = art(pkg);
        if (art != 0) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            Bitmap drawing = BitmapFactory.decodeResource(c.getResources(), art, options);
            canvas.drawBitmap(drawing, null, new Rect(0, 0, TILE_W, TILE_H), paint);
            drawing.recycle();
        } else if (banner != null) {
            background(canvas, paletteFor(pkg));
            banner.setBounds(0, 0, TILE_W, TILE_H);
            banner.draw(canvas);
        } else if (FIRE_HOME.equals(pkg)) {
            background(canvas, new int[] {0xFFFF7AB8, 0xFFB5176B});
            house(canvas);
        } else {
            composed(canvas, pkg, label, icon);
        }
        paint.setShader(new LinearGradient(0, 0, 0, TILE_H * 0.55f, 0x52FFFFFF, 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, TILE_W, TILE_H * 0.55f, paint);

        Bitmap out = Bitmap.createBitmap(TILE_W, TILE_H, Bitmap.Config.ARGB_8888);
        Canvas rounded = new Canvas(out);
        RectF all = new RectF(0, 0, TILE_W, TILE_H);
        paint.setShader(new BitmapShader(layer, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        rounded.drawRoundRect(all, TILE_RADIUS, TILE_RADIUS, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(0x66FFFFFF);
        all.inset(1.5f, 1.5f);
        rounded.drawRoundRect(all, TILE_RADIUS, TILE_RADIUS, paint);
        layer.recycle();
        return out;
    }

    private static void background(Canvas canvas, int[] colors) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, TILE_W, TILE_H, colors[0], colors[1], Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, TILE_W, TILE_H, paint);
    }

    private static int[] paletteFor(String pkg) {
        int[][] palette = {
            {0xFF5B9DFF, 0xFF3340D6}, {0xFF4BE39A, 0xFF079A68}, {0xFF38E0D0, 0xFF0B7F93},
            {0xFFA48BFF, 0xFF5330D0}, {0xFFFF7AB8, 0xFFB5176B},
        };
        return palette[(pkg.hashCode() & 0x7fffffff) % palette.length];
    }

    /** Appli sans logo ni bannière : sa couleur dominante, son icône arrondie à gauche, son nom à droite. */
    private static void composed(Canvas canvas, String pkg, String label, Drawable icon) {
        background(canvas, icon == null ? paletteFor(pkg) : dominant(pkg, icon));
        int left = 28;
        if (icon != null) {
            int size = 118;
            Bitmap square = render(icon, size);
            BitmapShader shader = new BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix move = new Matrix();
            move.setTranslate(left, (TILE_H - size) / 2f);
            shader.setLocalMatrix(move);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            paint.setShader(shader);
            RectF at = new RectF(left, (TILE_H - size) / 2f, left + size, (TILE_H + size) / 2f);
            canvas.drawRoundRect(at, 30, 30, paint);
            left += size + 22;
        }
        name(canvas, label, left, TILE_W - 24);
    }

    /** Le nom sur une ou deux lignes, aussi grand que la place le permet, centré entre left et right. */
    private static void name(Canvas canvas, String label, int left, int right) {
        TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(0xFFFFFFFF);
        text.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        text.setTextAlign(Paint.Align.CENTER);
        text.setShadowLayer(6, 0, 2, 0x66000000);
        float room = right - left;
        List<String> lines = new ArrayList<>();
        float size;
        for (size = 58; ; size -= 3) {
            text.setTextSize(size);
            lines.clear();
            String line = "";
            for (String word : label.trim().split("\\s+")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && text.measureText(longer) > room) {
                    lines.add(line);
                    line = word;
                } else {
                    line = longer;
                }
            }
            lines.add(line);
            boolean fits = lines.size() <= 2;
            for (String l : lines) {
                fits &= text.measureText(l) <= room;
            }
            if (fits || size <= 31) {
                break;
            }
        }
        int count = Math.min(2, lines.size());
        float baseline = TILE_H / 2f - (text.ascent() + text.descent()) / 2 - (count - 1) * size * 0.55f;
        for (int i = 0; i < count; i++) {
            String shown = TextUtils.ellipsize(lines.get(i), text, room, TextUtils.TruncateAt.END).toString();
            canvas.drawText(shown, left + room / 2, baseline + i * size * 1.1f, text);
        }
    }

    private static Bitmap render(Drawable icon, int size) {
        Bitmap square = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, size, size);
        icon.draw(new Canvas(square));
        return square;
    }

    /** Un dégradé dans la teinte la plus présente de l'icône ; une palette fixe si elle est grise. */
    private static int[] dominant(String pkg, Drawable icon) {
        Bitmap small = render(icon, 32);
        float[] hsv = new float[3];
        double x = 0, y = 0, weight = 0;
        for (int i = 0; i < 32; i++) {
            for (int j = 0; j < 32; j++) {
                int pixel = small.getPixel(i, j);
                if (Color.alpha(pixel) < 128) {
                    continue;
                }
                Color.colorToHSV(pixel, hsv);
                double w = hsv[1] * hsv[2];
                x += Math.cos(Math.toRadians(hsv[0])) * w;
                y += Math.sin(Math.toRadians(hsv[0])) * w;
                weight += w;
            }
        }
        small.recycle();
        if (weight < 20) {
            return paletteFor(pkg);
        }
        float hue = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
        return new int[] {
            Color.HSVToColor(new float[] {hue, 0.62f, 0.82f}),
            Color.HSVToColor(new float[] {hue, 0.85f, 0.38f}),
        };
    }

    private static void house(Canvas canvas) {
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(0xFFFFFFFF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(9);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        canvas.save();
        float scale = TILE_W / 322f;
        canvas.scale(scale, scale);
        float cx = 161, cy = 98;
        Path path = new Path();
        path.moveTo(cx - 48, cy);
        path.lineTo(cx, cy - 42);
        path.lineTo(cx + 48, cy);
        path.moveTo(cx - 34, cy - 8);
        path.lineTo(cx - 34, cy + 42);
        path.lineTo(cx + 34, cy + 42);
        path.lineTo(cx + 34, cy - 8);
        canvas.drawPath(path, line);
        canvas.restore();
    }
}
