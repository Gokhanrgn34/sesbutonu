package com.gokhan.sesbutonu;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.widget.Switch;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.CompoundButton;
import android.view.ContextThemeWrapper;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.SweepGradient;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Yüzen butonu ve ses panelini gösteren servis. */
public class FloatService extends Service {
    static final String ACTION_STOP = "stop";
    static final String ACTION_RELOAD = "reload";
    static boolean running;

    private static final int OVERLAY = 2038; // TYPE_APPLICATION_OVERLAY

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Eq eq = new Eq();
    private boolean keepOpen;
    private WindowManager wm;
    private AudioManager am;
    private View button, panel;
    private WindowManager.LayoutParams buttonLp;
    private final List<VolumeSlider> sliders = new ArrayList<VolumeSlider>();
    private final List<Integer> streams = new ArrayList<Integer>();

    private final Runnable fade = new Runnable() {
        public void run() {
            if (button != null) button.animate().alpha(Prefs.get(FloatService.this).getInt("alpha", 60) / 100f).setDuration(300);
        }
    };
    private final Runnable autoClose = new Runnable() {
        public void run() {
            closePanel();
        }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (AudioManager.RINGER_MODE_CHANGED_ACTION.equals(i.getAction())) {
                if (!isInitialStickyBroadcast() && Prefs.get(c).getBoolean("muteWithRinger", false)
                        && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
                    setVolume(AudioManager.STREAM_MUSIC, 0);
                }
            }
            refresh();
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        IntentFilter f = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        registerReceiver(receiver, f);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(1, notification());
        String a = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(a)) {
            Prefs.get(this).edit().putBoolean("enabled", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        closePanel();
        removeButton();
        addButton();
        if (Prefs.get(this).getBoolean("eqOn", false)) eq.open(this);
        running = true;
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        closePanel();
        removeButton();
        eq.release();
        unregisterReceiver(receiver);
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (button != null) {
            closePanel();
            removeButton();
            addButton();
        }
    }

    private Notification notification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b = new Notification.Builder(this);
        if (Build.VERSION.SDK_INT >= 26) {
            // Derleme API 23 ile yapıldığı için bildirim kanalı yansıma ile kurulur.
            try {
                Class<?> ch = Class.forName("android.app.NotificationChannel");
                Object channel = ch.getConstructor(String.class, CharSequence.class, int.class)
                        .newInstance("buton", "Yüzen buton", 1);
                NotificationManager.class.getMethod("createNotificationChannel", ch).invoke(nm, channel);
                Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, "buton");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        int immutable = 0x04000000; // FLAG_IMMUTABLE
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), immutable);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, FloatService.class).setAction(ACTION_STOP), immutable);
        return b.setSmallIcon(R.drawable.ic_media)
                .setContentTitle("Ses Butonu açık")
                .setContentText("Ayarlar için dokun")
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, "Kapat", stop).build())
                .setOngoing(true)
                .build();
    }

    private WindowManager.LayoutParams params(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        return p;
    }

    private int screenW() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int screenH() {
        return getResources().getDisplayMetrics().heightPixels;
    }

    /** Beyaz daire, renkli hale ve küçük nokta. */
    private static class Bubble extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] ring;

        Bubble(Context c, int[] theme) {
            super(c);
            ring = new int[theme.length + 1];
            System.arraycopy(theme, 0, ring, 0, theme.length);
            ring[theme.length] = theme[0];
        }

        @Override
        protected void onDraw(Canvas cv) {
            float r = getWidth() / 2f;
            p.setShader(new SweepGradient(r, r, ring, null));
            cv.drawCircle(r, r, r, p);
            p.setShader(null);
            p.setColor(0xFFFBF5FA);
            cv.drawCircle(r, r, r * 0.72f, p);
            p.setColor(0xFF8B3A86);
            cv.drawCircle(r * 1.2f, r * 0.68f, r * 0.12f, p);
        }
    }

    private void addButton() {
        final SharedPreferences pr = Prefs.get(this);
        final int size = Ui.dp(this, pr.getInt("size", 36));
        int[] theme = Prefs.colors(this);
        if (pr.getInt("theme", 0) == 0) theme = new int[]{0xFF8FC2FF, 0xFFD58CFF};
        button = new Bubble(this, theme);
        buttonLp = params(size, size);
        buttonLp.x = pr.getBoolean("left", false) ? 0 : screenW() - size;
        buttonLp.y = Math.max(0, Math.min(screenH() - size, (int) (pr.getFloat("y", 0.4f) * screenH())));
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        button.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved, longPressed;
            final Runnable longPress = new Runnable() {
                public void run() {
                    longPressed = true;
                    openSettings();
                }
            };

            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = buttonLp.x;
                        startY = buttonLp.y;
                        moved = longPressed = false;
                        handler.removeCallbacks(fade);
                        v.animate().cancel();
                        v.setAlpha(1);
                        handler.postDelayed(longPress, 600);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (!moved && Math.hypot(dx, dy) > slop) {
                            moved = true;
                            handler.removeCallbacks(longPress);
                        }
                        if (moved) {
                            buttonLp.x = Math.max(0, Math.min(screenW() - size, startX + (int) dx));
                            buttonLp.y = Math.max(0, Math.min(screenH() - size, startY + (int) dy));
                            wm.updateViewLayout(v, buttonLp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        handler.removeCallbacks(longPress);
                        if (moved) {
                            boolean left = buttonLp.x + size / 2 < screenW() / 2;
                            if (pr.getBoolean("snap", true)) {
                                buttonLp.x = left ? 0 : screenW() - size;
                                wm.updateViewLayout(v, buttonLp);
                            }
                            pr.edit().putBoolean("left", left).putFloat("y", buttonLp.y / (float) screenH()).apply();
                        } else if (!longPressed && e.getActionMasked() == MotionEvent.ACTION_UP) {
                            showPanel(pr.getBoolean("fullFirst", false));
                        }
                        handler.postDelayed(fade, 2000);
                        return true;
                }
                return false;
            }
        });
        wm.addView(button, buttonLp);
        handler.postDelayed(fade, 2000);
    }

    private void removeButton() {
        if (button != null) wm.removeView(button);
        button = null;
    }

    private void openSettings() {
        closePanel();
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void closePanel() {
        handler.removeCallbacks(autoClose);
        keepOpen = false;
        sliders.clear();
        streams.clear();
        if (panel != null) wm.removeView(panel);
        panel = null;
        if (button != null) button.setVisibility(View.VISIBLE);
    }

    private void touchPanel() {
        handler.removeCallbacks(autoClose);
        int sec = Prefs.get(this).getInt("timeout", 5);
        if (sec > 0 && !keepOpen) handler.postDelayed(autoClose, sec * 1000L);
    }

    private void showPanel(boolean full) {
        closePanel();
        FrameLayout root = new FrameLayout(this) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent e) {
                touchPanel();
                return super.dispatchTouchEvent(e);
            }
        };
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                closePanel();
            }
        });
        if (full) buildFull(root);
        else buildSingle(root);
        panel = root;
        button.setVisibility(View.GONE);
        WindowManager.LayoutParams lp = params(-1, -1);
        if (full) {
            lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            lp.dimAmount = 0.45f;
        }
        wm.addView(panel, lp);
        refresh();
        touchPanel();
    }

    private VolumeSlider slider(final int stream, int icon, boolean more) {
        VolumeSlider s = new VolumeSlider(this, icon, Prefs.colors(this), more);
        s.listener = new VolumeSlider.Listener() {
            public void onChange(int v) {
                setVolume(stream, v);
            }

            public void onMore() {
                showPanel(true);
            }
        };
        sliders.add(s);
        streams.add(stream);
        return s;
    }

    /** Butonun yanında tek medya (aramada: arama) sürgüsü. */
    private void buildSingle(FrameLayout root) {
        boolean call = am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION;
        int w = Ui.dp(this, 56), h = Ui.dp(this, 230), m = Ui.dp(this, 10);
        VolumeSlider s = slider(call ? AudioManager.STREAM_VOICE_CALL : AudioManager.STREAM_MUSIC,
                call ? R.drawable.ic_call : R.drawable.ic_media, true);
        s.setClickable(true);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.LEFT);
        p.leftMargin = buttonLp.x + buttonLp.width / 2 < screenW() / 2 ? m : screenW() - w - m;
        p.topMargin = Math.max(m, Math.min(screenH() - h - m * 6, buttonLp.y + buttonLp.height / 2 - h / 2));
        root.addView(s, p);
    }

    /** Tüm seslerin yan yana olduğu karıştırıcı. */
    private void buildFull(FrameLayout root) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        final Prefs.Skin skin = Prefs.skin(this);
        card.setBackground(Ui.round(this, skin.card & 0x00FFFFFF | 0xF2000000, 28));
        int pad = Ui.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);

        TextView title = Ui.text(this, "Ses", 18, skin.fg);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        LinearLayout row = new LinearLayout(this);
        int[][] list = {
                {AudioManager.STREAM_SYSTEM, R.drawable.ic_system},
                {AudioManager.STREAM_RING, R.drawable.ic_ring},
                {AudioManager.STREAM_NOTIFICATION, R.drawable.ic_notif},
                {AudioManager.STREAM_MUSIC, R.drawable.ic_media},
                {AudioManager.STREAM_VOICE_CALL, R.drawable.ic_call},
                {AudioManager.STREAM_ALARM, R.drawable.ic_alarm},
        };
        int h = Math.min(Ui.dp(this, 230), screenH() - Ui.dp(this, 210));
        for (int[] item : list) {
            FrameLayout cell = new FrameLayout(this);
            cell.addView(slider(item[0], item[1], false), new FrameLayout.LayoutParams(Ui.dp(this, 42), h, Gravity.CENTER_HORIZONTAL));
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = rp.bottomMargin = Ui.dp(this, 12);
        card.addView(row, rp);

        if (Prefs.get(this).getBoolean("mediaKeys", true)) {
            LinearLayout media = new LinearLayout(this);
            media.addView(mediaKey(R.drawable.ic_prev, KeyEvent.KEYCODE_MEDIA_PREVIOUS), new LinearLayout.LayoutParams(0, -2, 1));
            media.addView(mediaKey(R.drawable.ic_play, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE), new LinearLayout.LayoutParams(0, -2, 1));
            media.addView(mediaKey(R.drawable.ic_next, KeyEvent.KEYCODE_MEDIA_NEXT), new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(media);
        }

        View line = new View(this);
        line.setBackgroundColor(skin.accent);
        card.addView(line, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));

        LinearLayout bottom = new LinearLayout(this);
        bottom.addView(shortcut(R.drawable.ic_bt, Settings.ACTION_BLUETOOTH_SETTINGS), new LinearLayout.LayoutParams(0, -2, 1));
        bottom.addView(ringerKey(), new LinearLayout.LayoutParams(0, -2, 1));
        bottom.addView(eqKey(), new LinearLayout.LayoutParams(0, -2, 1));
        bottom.addView(shortcut(R.drawable.ic_tune, null), new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(bottom);

        int width = Math.min(screenW() - Ui.dp(this, 24), Ui.dp(this, 400));
        root.addView(card, new FrameLayout.LayoutParams(width, -2, Gravity.CENTER));
    }

    private ImageView key(int icon) {
        ImageView v = new ImageView(this);
        v.setImageResource(icon);
        v.setColorFilter(Prefs.skin(this).fg);
        v.setScaleType(ImageView.ScaleType.CENTER);
        int p = Ui.dp(this, 12);
        v.setPadding(p, p, p, p);
        return v;
    }

    private View mediaKey(int icon, final int code) {
        ImageView v = key(icon);
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
            }
        });
        return v;
    }

    /** Sesli → titreşim → sessiz. */
    private View ringerKey() {
        ImageView v = key(R.drawable.ic_dnd);
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                int m = am.getRingerMode();
                int next = m == AudioManager.RINGER_MODE_NORMAL ? AudioManager.RINGER_MODE_VIBRATE
                        : m == AudioManager.RINGER_MODE_VIBRATE ? AudioManager.RINGER_MODE_SILENT
                        : AudioManager.RINGER_MODE_NORMAL;
                try {
                    am.setRingerMode(next);
                    String name = next == AudioManager.RINGER_MODE_NORMAL ? "Sesli"
                            : next == AudioManager.RINGER_MODE_VIBRATE ? "Titreşim" : "Sessiz";
                    Toast.makeText(FloatService.this, name, Toast.LENGTH_SHORT).show();
                } catch (SecurityException e) {
                    askPolicy();
                }
                refresh();
            }
        });
        return v;
    }

    private View shortcut(int icon, final String action) {
        ImageView v = key(icon);
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                if (action == null) {
                    openSettings();
                    return;
                }
                closePanel();
                startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        });
        return v;
    }

    private View eqKey() {
        ImageView v = key(R.drawable.ic_eq);
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                showEq();
            }
        });
        return v;
    }

    private void showEq() {
        closePanel();
        keepOpen = true;
        final Context c = new ContextThemeWrapper(this, android.R.style.Theme_Material);
        final Prefs.Skin skin = Prefs.skin(this);
        FrameLayout root = new FrameLayout(this);
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                closePanel();
            }
        });
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        TextView title = Ui.text(c, "Ekolayzır", 20, skin.fg);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        if (!eq.open(this)) {
            card.addView(Ui.text(c, "Bu telefon uygulamaların genel ekolayzır kullanmasına izin vermiyor.", 15, skin.sub));
            card.addView(action(c, "Telefonun ses ayarlarını aç", new View.OnClickListener() {
                public void onClick(View v) {
                    closePanel();
                    startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            }));
        } else {
            Switch on = new Switch(c);
            on.setText("Ekolayzır açık");
            on.setTextColor(skin.fg);
            on.setChecked(Prefs.get(this).getBoolean("eqOn", false));
            on.setThumbTintList(ColorStateList.valueOf(skin.accent));
            on.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    Prefs.get(FloatService.this).edit().putBoolean("eqOn", checked).apply();
                    eq.apply(FloatService.this);
                }
            });
            card.addView(on);

            LinearLayout row = null;
            for (int i = 0; i < Eq.PRESETS.length; i++) {
                if (i % 3 == 0) {
                    row = new LinearLayout(c);
                    card.addView(row);
                }
                final int preset = i;
                row.addView(action(c, Eq.PRESETS[i], new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.get(FloatService.this).edit().putBoolean("eqOn", true).apply();
                        eq.preset(FloatService.this, preset);
                        showEq();
                    }
                }), new LinearLayout.LayoutParams(0, -2, 1));
            }
            for (int b = 0; b < eq.bands(); b++) {
                int hz = eq.hz(b);
                String name = hz >= 1000 ? (hz / 100 / 10f) + " kHz" : hz + " Hz";
                eqSeek(c, card, name, "eqBand" + b, eq.min(), eq.max(), eq.level(this, b), true);
            }
            if (eq.hasBass()) {
                eqSeek(c, card, "Bas güçlendirme", "bass", 0, 1000, Prefs.get(this).getInt("bass", 0), false);
            }
        }

        ScrollView scroll = new ScrollView(c);
        scroll.setClickable(true);
        scroll.setBackground(Ui.round(this, skin.card & 0x00FFFFFF | 0xF5000000, 28));
        scroll.addView(card);
        int width = Math.min(screenW() - Ui.dp(this, 24), Ui.dp(this, 400));
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(width, -2, Gravity.CENTER);
        fp.topMargin = fp.bottomMargin = Ui.dp(this, 48);
        root.addView(scroll, fp);
        panel = root;
        button.setVisibility(View.GONE);
        WindowManager.LayoutParams lp = params(-1, -1);
        lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        lp.dimAmount = 0.45f;
        wm.addView(panel, lp);
    }

    private TextView action(Context c, String label, View.OnClickListener l) {
        Prefs.Skin skin = Prefs.skin(this);
        TextView t = Ui.text(c, label, 14, skin.fg);
        t.setGravity(Gravity.CENTER);
        int p = Ui.dp(this, 10);
        t.setPadding(p, p, p, p);
        GradientDrawable d = Ui.round(this, 0, 14);
        d.setStroke(Ui.dp(this, 1), skin.accent);
        t.setBackground(d);
        t.setOnClickListener(l);
        return t;
    }

    private void eqSeek(Context c, LinearLayout card, final String name, final String key, final int min, int max,
                        int value, final boolean band) {
        Prefs.Skin skin = Prefs.skin(this);
        final TextView label = Ui.text(c, eqLabel(name, value, band), 13, skin.sub);
        label.setPadding(0, Ui.dp(this, 10), 0, 0);
        card.addView(label);
        SeekBar s = new SeekBar(c);
        s.setMax(max - min);
        s.setProgress(value - min);
        s.setProgressTintList(ColorStateList.valueOf(skin.accent));
        s.setThumbTintList(ColorStateList.valueOf(skin.accent));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int v = progress + min;
                label.setText(eqLabel(name, v, band));
                Prefs.get(FloatService.this).edit().putInt(key, v).putBoolean("eqOn", true).apply();
                eq.apply(FloatService.this);
            }

            public void onStartTrackingTouch(SeekBar bar) {
            }

            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        card.addView(s);
    }

    private static String eqLabel(String name, int v, boolean band) {
        return name + ":  " + (band ? (v > 0 ? "+" : "") + (v / 100) + " dB" : (v / 10) + "%");
    }

    private void askPolicy() {
        closePanel();
        Toast.makeText(this, "Sessize almak için \"Rahatsız Etmeyin\" izni ver", Toast.LENGTH_LONG).show();
        startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void setVolume(int stream, int value) {
        try {
            am.setStreamVolume(stream, value, 0);
        } catch (SecurityException e) {
            askPolicy();
        }
    }

    private int minVolume(int stream) {
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                return (Integer) AudioManager.class.getMethod("getStreamMinVolume", int.class).invoke(am, stream);
            } catch (Exception ignored) {
                return 0;
            }
        }
        return 0;
    }

    private void refresh() {
        for (int i = 0; i < sliders.size(); i++) {
            int s = streams.get(i);
            sliders.get(i).set(minVolume(s), am.getStreamMaxVolume(s), am.getStreamVolume(s));
        }
    }
}
