package com.liquidhome.tv;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextClock;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/**
 * Fire OS 5 envoie toujours la touche Accueil à l'accueil d'Amazon. Il autorise en revanche ADB à accorder
 * READ_LOGS, et chaque appui laisse une ligne « START u0 {... category.HOME ... cmp=com.amazon.tv.launcher/ »
 * dans le journal : ce service la guette et ramène le menu. Méthode reprise du projet firehome (licence MIT),
 * github.com/whyashthakker/debloat-fire-stick-claude-code.
 *
 * Android 5.1 retarde de 5 secondes toute ouverture d'écran après la touche Accueil. Pendant ce temps, un
 * « rideau » (une fenêtre posée par-dessus) cache l'accueil d'Amazon et avale les appuis.
 */
public class HomeWatcher extends Service {
    private static final String TAG = "MenuLiquid";
    /** Au-delà de ce nombre d'ouvertures sans affichage réussi, on laisse Amazon tranquille. */
    private static final int MAX_FAILURES = 3;
    /** Le rideau tombe de lui-même après ce délai, quoi qu'il arrive. */
    private static final long CURTAIN_MAX_MS = 9000;
    private static final long BOOT_WINDOW_MS = 3 * 60 * 1000L;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Construit une fois, puis posé et retiré à chaque fois. */
    private static View curtain;
    private static boolean raised;

    private static final Runnable DROP_CURTAIN = new Runnable() {
        @Override
        public void run() {
            MAIN.removeCallbacks(this);
            if (raised) {
                WindowManager windows = (WindowManager) curtain.getContext().getSystemService(WINDOW_SERVICE);
                windows.removeViewImmediate(curtain);
                raised = false;
                Log.i(TAG, "rideau retiré");
            }
        }
    };

    private long lastLaunch;
    private volatile boolean takenOver;
    private int amazonUid = -1;
    private Thread reader;

    /** Le menu est à l'écran : on remet le compteur d'échecs à zéro et on retire le rideau. */
    static void confirmShown(Context context) {
        Log.i(TAG, "menu affiché à " + SystemClock.elapsedRealtime() + " ms");
        context.getSharedPreferences("watcher", MODE_PRIVATE).edit().putInt("failures", 0).apply();
        MAIN.postDelayed(DROP_CURTAIN, 150);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (reader == null) {
            Log.i(TAG, "surveillance démarrée à " + SystemClock.elapsedRealtime() + " ms");
            if (booting()) {
                // un échec d'un démarrage précédent ne doit pas priver celui-ci du menu
                getSharedPreferences("watcher", MODE_PRIVATE).edit().putInt("failures", 0).commit();
                watchBoot();
            }
            try {
                amazonUid = getPackageManager().getApplicationInfo(Apps.AMAZON_HOME, 0).uid;
            } catch (PackageManager.NameNotFoundException e) {
                Log.w(TAG, "accueil Amazon introuvable");
            }
            // au premier plan : sur 1 Go de mémoire, Android arrêterait sinon la surveillance
            startForeground(1, new Notification.Builder(this)
                    .setSmallIcon(R.drawable.icon)
                    .setContentTitle(getString(R.string.app_name))
                    .setPriority(Notification.PRIORITY_MIN)
                    .build());
            reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    follow();
                }
            }, "home-watcher");
            reader.setDaemon(true);
            reader.start();
        }
        return START_STICKY;
    }

    private void follow() {
        catchUp();
        while (true) {
            Process logcat = null;
            try {
                // -T 1 part de la dernière ligne : les anciens appuis ne sont pas rejoués
                logcat = new ProcessBuilder("logcat", "-v", "brief", "-T", "1", "ActivityManager:I", "*:S")
                        .redirectErrorStream(true).start();
                BufferedReader lines = new BufferedReader(new InputStreamReader(logcat.getInputStream()));
                for (String line; (line = lines.readLine()) != null; ) {
                    if (isHomeRequest(line)) {
                        takeOver();
                    }
                }
            } catch (IOException e) {
                // journal interrompu : nouvel essai ci-dessous
            } finally {
                if (logcat != null) {
                    logcat.destroy();
                }
            }
            SystemClock.sleep(2000);
        }
    }

    /** Au démarrage, ne prend la place d'Amazon que si son accueil est la dernière chose ouverte. */
    private void catchUp() {
        String last = null;
        try {
            Process dump = new ProcessBuilder("logcat", "-d", "-v", "brief", "ActivityManager:I", "*:S")
                    .redirectErrorStream(true).start();
            BufferedReader lines = new BufferedReader(new InputStreamReader(dump.getInputStream()));
            for (String line; (line = lines.readLine()) != null; ) {
                if (line.contains("START u0")) {
                    last = line;
                }
            }
            dump.destroy();
        } catch (IOException e) {
            return;
        }
        if (last == null) {
            return;
        }
        // Juste après le démarrage, personne n'a encore demandé les Réglages : tout accueil Amazon compte.
        if (booting() ? isAmazonHome(last) : isHomeRequest(last)) {
            takeOver();
        }
    }

    private static boolean booting() {
        return SystemClock.elapsedRealtime() < BOOT_WINDOW_MS;
    }

    /** Réveillé avant que l'accueil d'Amazon existe, ou pendant qu'il s'ouvre : on regarde à nouveau. */
    private void watchBoot() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                while (!takenOver && booting()) {
                    SystemClock.sleep(3000);
                    if (!takenOver) {
                        catchUp();
                    }
                }
            }
        }, "boot-watch").start();
    }

    /** Une ligne du journal qui ouvre l'accueil d'Amazon sans venir de ce menu. */
    private boolean isAmazonHome(String line) {
        return line.contains("android.intent.category.HOME")
                && line.contains("cmp=" + Apps.AMAZON_HOME + "/")
                && !line.contains("from uid " + getApplicationInfo().uid + " ");
    }

    /**
     * Vrai quand le système (touche Accueil, démarrage) ouvre l'accueil d'Amazon. Les ouvertures venant
     * d'Amazon lui-même (c'est ainsi qu'il affiche les Réglages) ou de ce menu (carte « Accueil Fire TV »)
     * sont voulues : on les laisse.
     */
    private boolean isHomeRequest(String line) {
        return isAmazonHome(line) && !line.contains("from uid " + amazonUid + " ");
    }

    private synchronized void takeOver() {
        takenOver = true;
        long now = SystemClock.elapsedRealtime();
        if (now - lastLaunch < 1500) {
            return;
        }
        int failures = getSharedPreferences("watcher", MODE_PRIVATE).getInt("failures", 0);
        if (failures >= MAX_FAILURES) {
            return; // le menu plante : l'accueil d'Amazon reste utilisable
        }
        getSharedPreferences("watcher", MODE_PRIVATE).edit().putInt("failures", failures + 1).commit();
        lastLaunch = now;
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                raiseCurtain();
            }
        });
        Intent home = new Intent(this, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        try {
            PendingIntent.getActivity(this, 0, home, PendingIntent.FLAG_UPDATE_CURRENT).send();
        } catch (PendingIntent.CanceledException e) {
            startActivity(home);
        }
    }

    private void raiseCurtain() {
        MAIN.removeCallbacks(DROP_CURTAIN);
        if (!raised) {
            Context app = getApplicationContext();
            if (curtain == null) {
                curtain = buildCurtain(app);
            }
            WindowManager.LayoutParams where = new WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.OPAQUE);
            try {
                ((WindowManager) app.getSystemService(WINDOW_SERVICE)).addView(curtain, where);
                raised = true;
                Log.i(TAG, "rideau posé");
            } catch (RuntimeException e) {
                Log.w(TAG, "rideau refusé par le système", e);
                return;
            }
        }
        MAIN.postDelayed(DROP_CURTAIN, CURTAIN_MAX_MS);
    }

    private static View buildCurtain(Context app) {
        FrameLayout view = new FrameLayout(app);
        ImageView wall = new ImageView(app);
        wall.setImageBitmap(HomeView.picture(app.getResources(), R.drawable.wallpaper));
        wall.setScaleType(ImageView.ScaleType.FIT_XY);
        view.addView(wall);
        TextClock clock = new TextClock(app);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(72);
        clock.setTextColor(0xFFFFFFFF);
        view.addView(clock, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        view.setFocusable(true);
        return view;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
