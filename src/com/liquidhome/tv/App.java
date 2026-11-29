package com.liquidhome.tv;

import android.content.Intent;
import android.graphics.Bitmap;

/** Une case du menu : une appli installée, ou le retour à l'accueil Fire TV. */
final class App {
    final String id;
    final String label;
    final String hint;
    final Intent intent;
    final Bitmap tile;

    App(String id, String label, String hint, Intent intent, Bitmap tile) {
        this.id = id;
        this.label = label;
        this.hint = hint;
        this.intent = intent;
        this.tile = tile;
    }
}
