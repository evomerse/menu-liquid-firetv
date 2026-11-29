package com.liquidhome.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.service.dreams.DreamService;
import android.text.format.DateFormat;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * La veille du stick, à la place des photos d'Amazon : l'heure sur le fond du menu, assombri. La carte
 * change de place chaque minute pour ne pas marquer l'écran. La mise en sommeil du stick reste celle de Fire OS.
 */
public class ClockDream extends DreamService {
    private final Handler handler = new Handler();
    private ClockView view;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            view.invalidate();
            // au début de la minute suivante
            handler.postDelayed(this, 60000 - System.currentTimeMillis() % 60000);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false); // n'importe quelle touche réveille la TV
        setFullscreen(true);
        view = new ClockView(this);
        setContentView(view);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        handler.post(tick);
    }

    @Override
    public void onDreamingStopped() {
        handler.removeCallbacks(tick);
        super.onDreamingStopped();
    }

    private static final class ClockView extends View {
        /** Positions successives du coin haut gauche de la carte, dans un écran 1920x1080. */
        private static final float[][] PLACES = {
            {560, 330}, {150, 120}, {970, 540}, {960, 130}, {170, 560}, {540, 140}, {600, 560},
        };

        private final Bitmap wall;
        private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint frost = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF card = new RectF();

        ClockView(Context context) {
            super(context);
            wall = HomeView.picture(getResources(), R.drawable.wallpaper);
            Bitmap blur = HomeView.picture(getResources(), R.drawable.wallpaper_blur);
            BitmapShader shader = new BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix toScreen = new Matrix();
            toScreen.setScale(1920f / blur.getWidth(), 1080f / blur.getHeight());
            shader.setLocalMatrix(toScreen);
            frost.setShader(shader);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.scale(getWidth() / 1920f, getHeight() / 1080f);
            card.set(0, 0, 1920, 1080);
            canvas.drawBitmap(wall, null, card, image);
            canvas.drawColor(0xA6000000); // la nuit : le fond reste discret

            long now = System.currentTimeMillis();
            float[] place = PLACES[(int) (now / 60000 % PLACES.length)];
            card.set(place[0], place[1], place[0] + 800, place[1] + 410);
            canvas.drawRoundRect(card, 80, 80, frost);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x26FFFFFF);
            canvas.drawRoundRect(card, 80, 80, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(0x47FFFFFF);
            canvas.drawRoundRect(card, 80, 80, paint);

            Date date = new Date(now);
            String pattern = DateFormat.is24HourFormat(getContext()) ? "HH:mm" : "h:mm";
            String day = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(date);
            day = day.substring(0, 1).toUpperCase(Locale.FRANCE) + day.substring(1);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(0xF2FFFFFF);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            paint.setTextSize(240);
            canvas.drawText(new SimpleDateFormat(pattern, Locale.FRANCE).format(date), card.centerX(),
                    card.top + 245, paint);
            paint.setTextSize(52);
            paint.setColor(0xD9FFFFFF);
            canvas.drawText(day, card.centerX(), card.top + 345, paint);
            canvas.restore();
        }
    }
}
