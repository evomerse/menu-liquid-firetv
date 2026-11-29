package com.liquidhome.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tout l'écran, dessiné en un seul passage dans un repère 1920x1080, comme la maquette.
 * Le « verre » est une copie floutée du fond, préparée à l'avance : aucun flou calculé en direct.
 */
final class HomeView extends View {
    interface Host {
        void open(App app);

        void openTvSettings();

        void openFireHome();

        void askChildLock();

        /** Le premier affichage a réussi : le service peut continuer à ramener ce menu. */
        void onDrawn();
    }

    private static final int HOME = 0, ALL = 1, SETTINGS = 2;
    private static final int COLUMNS = 4, DOCK_PITCH = 330;
    private static final String[] TABS = {"Accueil", "Mes applis", "Réglages"};
    private static final float[][] TAB_X = {{605, 825}, {825, 1085}, {1085, 1315}};
    private static final String[][] CARDS = {
        {"Réglages de la TV", "Wi-Fi, son, image,", "télécommande, Bluetooth"},
        {"Accueil Fire TV", "L'écran d'Amazon,", "Accueil pour revenir"},
        {"Verrou enfant", "Cache la boutique", "et les réglages"},
    };
    private static final int[][] CARD_COLORS = {
        {0xFF5B9DFF, 0xFF3340D6}, {0xFF38E0D0, 0xFF0B7F93}, {0xFFA48BFF, 0xFF5330D0},
    };

    private static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    private final Host host;
    private final Bitmap wall;
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint frost = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Map<String, LinearGradient> gradients = new HashMap<>();
    private final RectF screen = new RectF(0, 0, 1920, 1080);
    private final RectF r = new RectF();
    private final RectF work = new RectF();
    private final RectF outer = new RectF();
    private final Path path = new Path();

    private List<App> dock = new ArrayList<>();
    private List<App> all = new ArrayList<>();
    private boolean locked;
    private String clock = "", date = "", memory = "";

    private int tab = HOME;
    private boolean inTabs;
    private int tabCursor, dockSel, gridSel, gridTop, cardSel;
    private float pop = 1f;
    private ValueAnimator animator;
    private boolean drawn;

    HomeView(Context context, Host host) {
        super(context);
        this.host = host;
        wall = picture(getResources(), R.drawable.wallpaper);
        Bitmap blur = picture(getResources(), R.drawable.wallpaper_blur);
        BitmapShader shader = new BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix toScreen = new Matrix();
        toScreen.setScale(1920f / blur.getWidth(), 1080f / blur.getHeight());
        shader.setLocalMatrix(toScreen);
        frost.setShader(shader);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        setFocusable(true);
    }

    private static final SparseArray<Bitmap> PICTURES = new SparseArray<>();

    /** Les fonds sont décodés une seule fois, et partagés avec le rideau. */
    static Bitmap picture(Resources resources, int id) {
        Bitmap picture = PICTURES.get(id);
        if (picture == null) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            picture = BitmapFactory.decodeResource(resources, id, options);
            PICTURES.put(id, picture);
        }
        return picture;
    }

    void setApps(List<App> dockApps, List<App> allApps, boolean childLock) {
        dock = dockApps;
        all = allApps;
        locked = childLock;
        if (locked) {
            tab = HOME;
            inTabs = false;
        }
        dockSel = clamp(dockSel, dock.size());
        gridSel = clamp(gridSel, all.size());
        keepRowVisible();
        invalidate();
    }

    void setInfo(String time, String day, String freeMemory) {
        clock = time;
        date = day;
        memory = freeMemory;
        invalidate();
    }

    /** Retour à l'accueil, sur la première appli. */
    void reset() {
        tab = HOME;
        inTabs = false;
        dockSel = 0;
        gridSel = 0;
        gridTop = 0;
        cardSel = 0;
        startPop();
    }

    /** Redemande à signaler le prochain affichage réussi (à chaque retour sur le menu). */
    void confirmNextDraw() {
        drawn = false;
        invalidate();
    }

    /** L'appli sélectionnée, ou null quand la sélection est ailleurs. */
    App focusedApp() {
        if (inTabs) {
            return null;
        }
        if (tab == HOME && !dock.isEmpty()) {
            return dock.get(dockSel);
        }
        if (tab == ALL && !all.isEmpty()) {
            return all.get(gridSel);
        }
        return null;
    }

    void move(int dx, int dy) {
        if (inTabs) {
            tabCursor = clamp(tabCursor + dx, TABS.length);
            if (dy > 0) {
                inTabs = false;
            }
        } else if (tab == HOME) {
            dockSel = clamp(dockSel + dx, dock.size());
            if (dy < 0) {
                toTabs();
            }
        } else if (tab == ALL) {
            if (dx != 0) {
                gridSel = clamp(gridSel + dx, all.size());
            } else if (dy < 0) {
                if (gridSel < COLUMNS) {
                    toTabs();
                } else {
                    gridSel -= COLUMNS;
                }
            } else if (dy > 0 && !all.isEmpty() && gridSel / COLUMNS < (all.size() - 1) / COLUMNS) {
                gridSel = Math.min(all.size() - 1, gridSel + COLUMNS);
            }
            keepRowVisible();
        } else {
            cardSel = clamp(cardSel + dx, CARDS.length);
            if (dy < 0) {
                toTabs();
            }
        }
        startPop();
    }

    void click() {
        if (inTabs) {
            tab = tabCursor;
            inTabs = false;
            startPop();
        } else if (tab == SETTINGS) {
            if (cardSel == 0) {
                host.openTvSettings();
            } else if (cardSel == 1) {
                host.openFireHome();
            } else {
                host.askChildLock();
            }
        } else {
            App app = focusedApp();
            if (app != null) {
                host.open(app);
            }
        }
    }

    private void toTabs() {
        if (!locked) {
            inTabs = true;
            tabCursor = tab;
        }
    }

    private void keepRowVisible() {
        int row = gridSel / COLUMNS;
        if (row < gridTop) {
            gridTop = row;
        } else if (row > gridTop + 1) {
            gridTop = row - 1;
        }
    }

    private static int clamp(int value, int size) {
        return Math.max(0, Math.min(value, size - 1));
    }

    private void startPop() {
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(0f, 1f).setDuration(120);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                pop = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(getWidth() / 1920f, getHeight() / 1080f);
        canvas.drawBitmap(wall, null, screen, image);
        if (locked) {
            drawLockPill(canvas);
        } else {
            drawTabs(canvas);
        }
        if (tab == ALL) {
            drawGrid(canvas);
        } else if (tab == SETTINGS) {
            drawSettings(canvas);
        } else {
            drawHome(canvas);
        }
        canvas.restore();
        if (!drawn) {
            drawn = true;
            host.onDrawn();
        }
    }

    private void drawTabs(Canvas canvas) {
        r.set(595, 54, 1325, 146);
        glass(canvas, r, 46);
        for (int i = 0; i < TABS.length; i++) {
            boolean focused = inTabs && i == tabCursor;
            boolean current = i == tab;
            r.set(TAB_X[i][0], 64, TAB_X[i][1], 136);
            if (focused) {
                fill.setColor(0xFFFFFFFF);
                canvas.drawRoundRect(r, 36, 36, fill);
            } else if (current) {
                fill.setColor(0x38FFFFFF);
                canvas.drawRoundRect(r, 36, 36, fill);
                line(canvas, r, 36, 2, 0x99FFFFFF);
            }
            label(canvas, TABS[i], r.centerX(), 112, 34, focused ? 0xFF17103F : 0xFFFFFFFF,
                    focused || current ? BOLD : MEDIUM, Paint.Align.CENTER);
        }
    }

    private void drawLockPill(Canvas canvas) {
        r.set(540, 54, 1380, 146);
        glass(canvas, r, 46);
        icon(canvas, 2, 600, 100, 22);
        label(canvas, "Verrou enfant · maintenir Menu 3 s", 645, 112, 34, 0xFFFFFFFF, MEDIUM,
                Paint.Align.LEFT);
    }

    private void drawHome(Canvas canvas) {
        App focused = dock.isEmpty() ? null : dock.get(dockSel);
        if (focused != null) {
            label(canvas, fit(focused.label, 1150, 128, BOLD), 96, 400, 128, 0xFFFFFFFF, BOLD,
                    Paint.Align.LEFT);
            label(canvas, fit(focused.hint, 1150, 40, MEDIUM), 100, 475, 40, 0xF2FFFFFF, MEDIUM,
                    Paint.Align.LEFT);
            r.set(100, 540, 196, 604);
            glass(canvas, r, 18);
            label(canvas, "OK", 148, 584, 32, 0xFFFFFFFF, BOLD, Paint.Align.CENTER);
            label(canvas, "pour ouvrir", 218, 585, 36, 0xF2FFFFFF, MEDIUM, Paint.Align.LEFT);
        }

        r.set(1304, 212, 1824, locked ? 512 : 596);
        glass(canvas, r, 64);
        label(canvas, clock, 1564, 372, 150, 0xFFFFFFFF, MEDIUM, Paint.Align.CENTER);
        label(canvas, date, 1564, 450, 38, 0xE6FFFFFF, MEDIUM, Paint.Align.CENTER);
        if (!locked) {
            fill.setColor(0x33FFFFFF);
            canvas.drawRect(1364, 504, 1764, 506, fill);
            label(canvas, memory, 1564, 558, 30, 0xE6FFFFFF, MEDIUM, Paint.Align.CENTER);
        }

        if (dock.isEmpty()) {
            label(canvas, "Le dock est vide : ajoute des applis depuis « Mes applis »", 960, 900, 36,
                    0xFFFFFFFF, MEDIUM, Paint.Align.CENTER);
            return;
        }
        float width = dock.size() * DOCK_PITCH + 126;
        float left = (1920 - width) / 2;
        r.set(left, 758, left + width, 1030);
        glass(canvas, r, 76);
        for (int i = 0; i < dock.size(); i++) {
            float slot = left + 83 + i * DOCK_PITCH;
            boolean selected = !inTabs && i == dockSel;
            float p = selected ? pop : 0;
            work.set(slot - 16 * p, 786 - 58 * p, slot + 290 + 16 * p, 961 - 37 * p);
            tile(canvas, dock.get(i), work, selected, inTabs && i == dockSel);
            int size = selected ? 34 : 30;
            Typeface face = selected ? BOLD : MEDIUM;
            label(canvas, fit(dock.get(i).label, 310, size, face), slot + 145, selected ? 998 : 1004, size,
                    selected ? 0xFFFFFFFF : 0xE6FFFFFF, face, Paint.Align.CENTER);
        }
    }

    private void drawGrid(Canvas canvas) {
        r.set(96, 180, 1824, 1020);
        glass(canvas, r, 80);
        label(canvas, "Mes applis", 168, 290, 62, 0xFFFFFFFF, BOLD, Paint.Align.LEFT);
        label(canvas, "Maintiens OK pour les options", 1752, 282, 34, 0xE6FFFFFF, MEDIUM,
                Paint.Align.RIGHT);
        int last = Math.min(all.size(), (gridTop + 2) * COLUMNS);
        for (int i = gridTop * COLUMNS; i < last; i++) {
            float x = 168 + (i % COLUMNS) * 408;
            float y = 346 + (i / COLUMNS - gridTop) * 320;
            boolean selected = !inTabs && i == gridSel;
            float p = selected ? pop : 0;
            work.set(x - 18 * p, y - 12 * p, x + 360 + 18 * p, y + 219 + 12 * p);
            tile(canvas, all.get(i), work, selected, false);
            int size = selected ? 36 : 32;
            Typeface face = selected ? BOLD : MEDIUM;
            label(canvas, fit(all.get(i).label, 380, size, face), x + 180, y + (selected ? 281 : 270), size,
                    0xFFFFFFFF, face, Paint.Align.CENTER);
        }
        if (last < all.size()) {
            label(canvas, "▼", 960, 1008, 26, 0xB3FFFFFF, REGULAR, Paint.Align.CENTER);
        }
    }

    private void drawSettings(Canvas canvas) {
        for (int i = 0; i < CARDS.length; i++) {
            boolean selected = !inTabs && i == cardSel;
            float p = selected ? pop : 0;
            float x = 140 + i * 560;
            work.set(x - 12 * p, 300 - 16 * p, x + 520 + 12 * p, 820 + 16 * p);
            glass(canvas, work, 72);
            if (selected) {
                ring(canvas, work, 72);
            }
            float cx = x + 260;
            r.set(cx - 90, 370, cx + 90, 550);
            fill.setColor(0xFF000000);
            fill.setShader(gradient(r, CARD_COLORS[i][0], CARD_COLORS[i][1]));
            canvas.drawRoundRect(r, 58, 58, fill);
            fill.setShader(null);
            icon(canvas, i, cx, 460, 44);
            label(canvas, CARDS[i][0], cx, 640, 44, 0xFFFFFFFF, BOLD, Paint.Align.CENTER);
            label(canvas, CARDS[i][1], cx, 702, 32, 0xEBFFFFFF, MEDIUM, Paint.Align.CENTER);
            label(canvas, CARDS[i][2], cx, 748, 32, 0xEBFFFFFF, MEDIUM, Paint.Align.CENTER);
        }
    }

    /** 0 : roue dentée, 1 : maison, 2 : cadenas. */
    private void icon(Canvas canvas, int kind, float cx, float cy, float s) {
        stroke.setStrokeWidth(s / 5);
        stroke.setColor(0xFFFFFFFF);
        path.reset();
        if (kind == 0) {
            path.addCircle(cx, cy, s * 0.30f, Path.Direction.CW);
            path.addCircle(cx, cy, s * 0.70f, Path.Direction.CW);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                path.moveTo(cx + (float) Math.cos(a) * s * 0.70f, cy + (float) Math.sin(a) * s * 0.70f);
                path.lineTo(cx + (float) Math.cos(a) * s, cy + (float) Math.sin(a) * s);
            }
        } else if (kind == 1) {
            path.moveTo(cx - s, cy);
            path.lineTo(cx, cy - s * 0.85f);
            path.lineTo(cx + s, cy);
            path.moveTo(cx - s * 0.70f, cy - s * 0.15f);
            path.lineTo(cx - s * 0.70f, cy + s * 0.85f);
            path.lineTo(cx + s * 0.70f, cy + s * 0.85f);
            path.lineTo(cx + s * 0.70f, cy - s * 0.15f);
        } else {
            path.addRect(cx - s * 0.75f, cy - s * 0.15f, cx + s * 0.75f, cy + s * 0.85f, Path.Direction.CW);
            path.moveTo(cx - s * 0.42f, cy - s * 0.15f);
            path.lineTo(cx - s * 0.42f, cy - s * 0.50f);
            path.cubicTo(cx - s * 0.42f, cy - s * 1.05f, cx + s * 0.42f, cy - s * 1.05f,
                    cx + s * 0.42f, cy - s * 0.50f);
            path.lineTo(cx + s * 0.42f, cy - s * 0.15f);
        }
        canvas.drawPath(path, stroke);
    }

    private void tile(Canvas canvas, App app, RectF at, boolean selected, boolean remembered) {
        canvas.drawBitmap(app.tile, null, at, image);
        float radius = Apps.TILE_RADIUS * at.width() / Apps.TILE_W;
        if (selected) {
            ring(canvas, at, radius);
        } else if (remembered) {
            line(canvas, at, radius, 3, 0x80FFFFFF);
        }
    }

    private void glass(Canvas canvas, RectF at, float radius) {
        canvas.drawRoundRect(at, radius, radius, frost);
        fill.setColor(0xFF000000); // la transparence du pinceau s'appliquerait aussi au dégradé
        fill.setShader(gradient(at, 0x38FFFFFF, 0x12FFFFFF));
        canvas.drawRoundRect(at, radius, radius, fill);
        fill.setShader(null);
        line(canvas, at, radius, 2, 0x47FFFFFF);
    }

    /** Les dégradés sont gardés en mémoire par position pour ne pas les recréer à chaque image. */
    private LinearGradient gradient(RectF at, int from, int to) {
        String key = (int) at.left + "," + (int) at.top + "," + (int) at.right + "," + (int) at.bottom + "," + from;
        LinearGradient g = gradients.get(key);
        if (g == null) {
            if (gradients.size() > 200) {
                gradients.clear();
            }
            g = new LinearGradient(at.left, at.top, at.right, at.bottom, from, to, Shader.TileMode.CLAMP);
            gradients.put(key, g);
        }
        return g;
    }

    /** Le seul signal de sélection : anneau blanc, liseré sombre autour pour les vignettes claires. */
    private void ring(Canvas canvas, RectF at, float radius) {
        outer.set(at);
        outer.inset(-11, -11);
        line(canvas, outer, radius + 11, 10, 0xA60A0030);
        outer.set(at);
        outer.inset(-3, -3);
        line(canvas, outer, radius + 3, 6, 0xFFFFFFFF);
    }

    private void line(Canvas canvas, RectF at, float radius, float width, int color) {
        stroke.setStrokeWidth(width);
        stroke.setColor(color);
        canvas.drawRoundRect(at, radius, radius, stroke);
    }

    private String fit(String s, float room, float size, Typeface face) {
        text.setTextSize(size);
        text.setTypeface(face);
        return TextUtils.ellipsize(s, text, room, TextUtils.TruncateAt.END).toString();
    }

    private void label(Canvas canvas, String s, float x, float baseline, float size, int color, Typeface face,
            Paint.Align align) {
        text.setTextSize(size);
        text.setTypeface(face);
        text.setColor(color);
        text.setTextAlign(Paint.Align.LEFT);
        float width = text.measureText(s);
        float left = align == Paint.Align.CENTER ? x - width / 2 : align == Paint.Align.RIGHT ? x - width : x;
        canvas.drawText(s, left, baseline, text);
    }
}
