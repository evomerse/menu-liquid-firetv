package com.liquidhome.tv;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** L'écran d'accueil : applis, réglages, verrou enfant et touches de la télécommande. */
public class HomeActivity extends Activity implements HomeView.Host {
    private static final long UNLOCK_MS = 3000;
    private static final int DOCK_SIZE = 5;
    /** Le dock tant que personne n'a rien choisi, puis de quoi remplacer les applis absentes. */
    private static final List<String> DEFAULT_DOCK = Arrays.asList(
            "org.jellyfin.androidtv", "org.smarttube.stable", "com.tailscale.ipn", Apps.STORE);
    private static final List<String> DOCK_SPARES = Arrays.asList(
            "com.amazon.firebat", "com.amazon.cloud9", "com.amazon.bueller.music");
    /** Cachées sous verrou enfant tant qu'un adulte n'en décide pas autrement. */
    private static final List<String> ADULT = Arrays.asList(
            Apps.STORE, Apps.FIRE_HOME, "com.amazon.cloud9", "com.android.documentsui",
            "com.android.providers.downloads.ui", "dnsfilter.android", "com.tailscale.ipn");

    /** Outils système et vitrines marchandes : masqués au départ, réaffichables depuis les options. */
    private static final List<String> CLUTTER = Arrays.asList(
            "com.amazon.alexashopping", "com.amazon.avod", "com.amazon.ftv.profilepicker",
            "com.amazon.ftv.screensaver", "com.amazon.gamehub", "com.amazon.hedwig",
            "com.amazon.minitv.android.app", "com.amazon.shoptv.firetv.client", "com.amazon.ssm");

    private final Handler handler = new Handler();
    private SharedPreferences prefs;
    private HomeView view;
    private List<App> installed;
    /** Le relâchement de Menu qui suit un déverrouillage ne doit pas ouvrir les options. */
    private boolean justUnlocked;

    private final Runnable unlock = new Runnable() {
        @Override
        public void run() {
            justUnlocked = true;
            prefs.edit().putBoolean("locked", false).apply();
            show();
            toast("Verrou enfant désactivé");
        }
    };

    private final BroadcastReceiver minute = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateInfo();
        }
    };

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Apps.forget();
            show();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("menu", MODE_PRIVATE);
        view = new HomeView(this, this);
        setContentView(view);
        getWindow().setBackgroundDrawable(null);
        view.requestFocus();
        startService(new Intent(this, HomeWatcher.class));

        IntentFilter changes = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addDataScheme("package");
        registerReceiver(packages, changes);
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(packages);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter time = new IntentFilter(Intent.ACTION_TIME_TICK);
        time.addAction(Intent.ACTION_TIME_CHANGED);
        time.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(minute, time);
        show();
        updateInfo();
        view.confirmNextDraw();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(unlock);
        unregisterReceiver(minute);
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        view.reset();
    }

    @Override
    public void onBackPressed() {
        view.reset(); // c'est l'accueil : Retour ramène à la première appli
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent event) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                view.move(-1, 0);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                view.move(1, 0);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                view.move(0, -1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                view.move(0, 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (event.getRepeatCount() == 0) {
                    event.startTracking();
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (event.getRepeatCount() == 0) {
                    event.startTracking();
                    if (isLocked()) {
                        handler.postDelayed(unlock, UNLOCK_MS);
                    }
                }
                return true;
            default:
                return super.onKeyDown(code, event);
        }
    }

    @Override
    public boolean onKeyLongPress(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            App app = view.focusedApp();
            if (app != null && !isLocked()) {
                options(app);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent event) {
        boolean shortPress = event.isTracking() && !event.isCanceled();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (shortPress) {
                    view.click();
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                handler.removeCallbacks(unlock);
                App app = view.focusedApp();
                if (shortPress && !justUnlocked && app != null && !isLocked()) {
                    options(app);
                }
                justUnlocked = false;
                return true;
            default:
                return super.onKeyUp(code, event);
        }
    }

    @Override
    public void open(App app) {
        if (Apps.FIRE_HOME.equals(app.id)) {
            openFireHome();
        } else {
            launch(app.intent);
        }
    }

    @Override
    public void openTvSettings() {
        launch(new Intent(Settings.ACTION_SETTINGS));
    }

    @Override
    public void openFireHome() {
        toast("Bouton Accueil pour revenir au menu");
        launch(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(Apps.AMAZON_HOME));
    }

    @Override
    public void askChildLock() {
        dialog().setTitle("Activer le verrou enfant ?")
                .setMessage("La boutique, les réglages et l'accueil Amazon seront cachés.\n"
                        + "Pour sortir : maintenir la touche Menu pendant 3 secondes.")
                .setPositiveButton("Activer", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        prefs.edit().putBoolean("locked", true).apply();
                        show();
                        view.reset();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    @Override
    public void onDrawn() {
        HomeWatcher.confirmShown(this);
    }

    private void options(final App app) {
        final List<String> dock = dockIds();
        final Set<String> hidden = set("hidden", CLUTTER);
        // une appli masquée ou désinstallée ne doit pas continuer à occuper une place dans le dock
        for (Iterator<String> it = dock.iterator(); it.hasNext(); ) {
            String id = it.next();
            if (hidden.contains(id) || !isInstalled(id)) {
                it.remove();
            }
        }
        final Set<String> adult = set("adult", ADULT);
        final List<String> names = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        if (dock.contains(app.id)) {
            names.add("Mettre en premier dans le dock");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    dock.remove(app.id);
                    dock.add(0, app.id);
                    saveDock(dock);
                }
            });
            names.add("Retirer du dock");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    dock.remove(app.id);
                    saveDock(dock);
                }
            });
        } else {
            names.add("Ajouter au dock");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    if (dock.size() >= DOCK_SIZE) {
                        toast("Le dock est plein : retire d'abord une appli");
                    } else {
                        dock.add(app.id);
                        saveDock(dock);
                    }
                }
            });
        }
        names.add(adult.contains(app.id) ? "Autoriser en mode enfant" : "Cacher en mode enfant");
        actions.add(new Runnable() {
            @Override
            public void run() {
                if (!adult.remove(app.id)) {
                    adult.add(app.id);
                }
                prefs.edit().putStringSet("adult", adult).apply();
            }
        });
        if (!Apps.FIRE_HOME.equals(app.id)) {
            names.add("Masquer");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    hidden.add(app.id);
                    prefs.edit().putStringSet("hidden", hidden).apply();
                }
            });
        }
        if (!hidden.isEmpty()) {
            names.add("Réafficher les applis masquées");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    // un ensemble vide, et non un effacement, pour que les masquages par défaut ne reviennent pas
                    prefs.edit().putStringSet("hidden", new HashSet<String>()).apply();
                }
            });
        }
        dialog().setTitle(app.label)
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        actions.get(which).run();
                        show();
                    }
                })
                .show();
    }

    private void show() {
        installed = Apps.all(this);
        boolean locked = isLocked();
        Set<String> hidden = set("hidden", CLUTTER);
        Set<String> adult = set("adult", ADULT);
        List<App> visible = new ArrayList<>();
        for (App app : installed) {
            if (!hidden.contains(app.id) && !(locked && adult.contains(app.id))) {
                visible.add(app);
            }
        }
        List<App> dock = new ArrayList<>();
        for (String id : dockIds()) {
            for (App app : visible) {
                if (app.id.equals(id)) {
                    dock.add(app);
                    break;
                }
            }
        }
        if (locked && dock.isEmpty()) {
            // aucune appli du dock n'est permise aux enfants : on propose les autres
            dock.addAll(visible.subList(0, Math.min(DOCK_SIZE, visible.size())));
        }
        view.setApps(dock, visible, locked);
    }

    /** Le dock enregistré, ou les premières applis tant que rien n'a été choisi. */
    private List<String> dockIds() {
        String saved = prefs.getString("dock", null);
        List<String> ids = new ArrayList<>();
        if (saved != null) {
            if (!saved.isEmpty()) {
                ids.addAll(Arrays.asList(saved.split("\n")));
            }
        } else if (installed != null) {
            Set<String> hidden = set("hidden", CLUTTER);
            for (String id : DEFAULT_DOCK) {
                if (isInstalled(id) && !hidden.contains(id)) {
                    ids.add(id);
                }
            }
            // une appli du dock par défaut manque : on complète avec celles d'Amazon
            for (String id : DOCK_SPARES) {
                if (ids.size() < DEFAULT_DOCK.size() && isInstalled(id) && !hidden.contains(id)) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private boolean isInstalled(String id) {
        for (App app : installed) {
            if (app.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private void saveDock(List<String> ids) {
        prefs.edit().putString("dock", TextUtils.join("\n", ids)).apply();
    }

    /** Une copie modifiable : Android interdit de changer l'ensemble qu'il renvoie. */
    private Set<String> set(String key, List<String> fallback) {
        return new HashSet<>(prefs.getStringSet(key, new HashSet<>(fallback)));
    }

    private boolean isLocked() {
        return prefs.getBoolean("locked", false);
    }

    private void updateInfo() {
        Date now = new Date();
        boolean h24 = android.text.format.DateFormat.is24HourFormat(this);
        String time = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm", Locale.FRANCE).format(now);
        String day = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(now);
        day = day.substring(0, 1).toUpperCase(Locale.FRANCE) + day.substring(1);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(memory);
        view.setInfo(time, day, (memory.availMem / (1024 * 1024)) + " Mo de mémoire libre");
    }

    private void launch(Intent intent) {
        try {
            startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            // appli absente, ou refus du système
            toast("Ouverture impossible");
        }
    }

    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
