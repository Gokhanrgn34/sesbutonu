package com.gokhan.sesbutonu;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Ayarlar ekranı. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF1C0818, CARD = 0xFF5A2845, SUB = 0xFFE3C9D8, BLUE = 0xFF4A9BFF;

    private SharedPreferences pr;
    private LinearLayout page;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pr = Prefs.get(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 12);
        page.setPadding(p, p, p, p * 3);
        scroll.addView(page);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
        if (pr.getBoolean("enabled", false) && Settings.canDrawOverlays(this)) BootReceiver.start(this);
    }

    private void build() {
        final int y = scroll.getScrollY();
        page.removeAllViews();
        TextView title = Ui.text(this, "Ses Butonu", 26, 0xFFFFFFFF);
        title.setPadding(Ui.dp(this, 8), Ui.dp(this, 20), 0, Ui.dp(this, 16));
        page.addView(title);

        LinearLayout c = card(null);
        boolean on = pr.getBoolean("enabled", false) && Settings.canDrawOverlays(this);
        toggle(c, "Yüzen buton", on ? "Açık" : "Kapalı", on, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean checked) {
                if (checked && !Settings.canDrawOverlays(MainActivity.this)) {
                    pr.edit().putBoolean("enabled", true).apply();
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                    return;
                }
                pr.edit().putBoolean("enabled", checked).apply();
                if (checked) BootReceiver.start(MainActivity.this);
                else stopService(new Intent(MainActivity.this, FloatService.class));
                v.post(new Runnable() {
                    public void run() {
                        build();
                    }
                });
            }
        });
        flag(c, "Telefon açılınca başlat", "Yeniden başlatınca buton geri gelir.", "boot", true);

        c = card("Buton");
        seek(c, "Buton boyutu", "size", 36, 80, 52, " dp");
        seek(c, "Boştayken görünürlük", "alpha", 15, 100, 60, "%");
        flag(c, "Kenara yapış", "Bırakınca en yakın kenara gider.", "snap", true);

        c = card("Ses panelini kişiselleştir");
        flag(c, "Direkt karıştırıcı aç", "Kapalıyken önce tek medya sürgüsü gelir, ••• ile hepsi açılır.", "fullFirst", false);
        flag(c, "Müzik tuşları", "Karıştırıcıda önceki / oynat / sonraki.", "mediaKeys", true);
        seek(c, "Panel kendiliğinden kapansın (0 = kapanmaz)", "timeout", 0, 15, 5, " sn");

        c = card("Renk efekti");
        themes(c);

        c = card("Ses davranışı");
        flag(c, "Medya davranış modu", "Telefon titreşim veya sessize alınınca medya sesi de kapanır (buton açıkken).",
                "muteWithRinger", false);
        link(c, "Rahatsız Etmeyin izni", "Panelden sessize alabilmek için gerekli.",
                new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        link(c, "Gelişmiş ses ayarları", "Telefonun kendi ses ayarlarını aç.", new Intent(Settings.ACTION_SOUND_SETTINGS));

        TextView tip = Ui.text(this, "İpucu: Butona dokun → ses. Basılı tut → ayarlar. Sürükle → taşı.", 13, SUB);
        tip.setPadding(Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8), 0);
        page.addView(tip);
        scroll.post(new Runnable() {
            public void run() {
                scroll.scrollTo(0, y);
            }
        });
    }

    /** Ayar değişince butonu yeni görünümle yeniden çizer. */
    private void reload() {
        if (FloatService.running) {
            startService(new Intent(this, FloatService.class).setAction(FloatService.ACTION_RELOAD));
        }
    }

    private LinearLayout card(String header) {
        if (header != null) {
            TextView h = Ui.text(this, header, 14, SUB);
            h.setPadding(Ui.dp(this, 10), Ui.dp(this, 16), 0, Ui.dp(this, 8));
            page.addView(h);
        }
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(this, CARD, 24));
        c.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4));
        page.addView(c);
        return c;
    }

    private void divider(LinearLayout c) {
        if (c.getChildCount() == 0) return;
        View line = new View(this);
        line.setBackgroundColor(0x33FFFFFF);
        c.addView(line, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));
    }

    private LinearLayout labels(String title, String sub) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(Ui.text(this, title, 17, 0xFFFFFFFF));
        if (sub != null) l.addView(Ui.text(this, sub, 13, SUB));
        l.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        return l;
    }

    private void toggle(LinearLayout c, String title, String sub, boolean value, CompoundButton.OnCheckedChangeListener l) {
        divider(c);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(labels(title, sub), new LinearLayout.LayoutParams(0, -2, 1));
        final Switch s = new Switch(this);
        s.setChecked(value);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[]{0xFFFFFFFF, 0xFFF3E6EE}));
        s.setTrackTintList(new ColorStateList(states, new int[]{BLUE, 0xFFB99AAC}));
        s.setOnCheckedChangeListener(l);
        row.addView(s);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                s.toggle();
            }
        });
        c.addView(row);
    }

    private void flag(LinearLayout c, String title, String sub, final String key, boolean def) {
        toggle(c, title, sub, pr.getBoolean(key, def), new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean checked) {
                pr.edit().putBoolean(key, checked).apply();
                reload();
            }
        });
    }

    private void seek(LinearLayout c, final String title, final String key, final int min, int max, int def, final String unit) {
        divider(c);
        final int value = pr.getInt(key, def);
        LinearLayout box = labels(title, value + unit);
        final TextView sub = (TextView) box.getChildAt(1);
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setProgress(value - min);
        s.setProgressTintList(ColorStateList.valueOf(BLUE));
        s.setThumbTintList(ColorStateList.valueOf(BLUE));
        s.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 6));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                sub.setText((progress + min) + unit);
                if (fromUser) pr.edit().putInt(key, progress + min).apply();
            }

            public void onStartTrackingTouch(SeekBar bar) {
            }

            public void onStopTrackingTouch(SeekBar bar) {
                reload();
            }
        });
        box.addView(s);
        c.addView(box);
    }

    private void link(LinearLayout c, String title, String sub, final Intent intent) {
        divider(c);
        LinearLayout l = labels(title, sub);
        l.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(intent);
            }
        });
        c.addView(l);
    }

    private void themes(LinearLayout c) {
        final List<RadioButton> radios = new ArrayList<RadioButton>();
        int selected = pr.getInt("theme", 0);
        LinearLayout row = null;
        for (int i = 0; i < Prefs.THEMES.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(this);
                row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
                c.addView(row);
            }
            final int index = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            View pill = new View(this);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, Prefs.THEMES[i]);
            d.setCornerRadius(Ui.dp(this, 20));
            pill.setBackground(d);
            cell.addView(pill, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 110)));
            TextView name = Ui.text(this, Prefs.THEME_NAMES[i], 11, SUB);
            name.setGravity(Gravity.CENTER);
            cell.addView(name);
            final RadioButton r = new RadioButton(this);
            r.setButtonTintList(ColorStateList.valueOf(BLUE));
            r.setChecked(i == selected);
            r.setClickable(false);
            radios.add(r);
            cell.addView(r, new LinearLayout.LayoutParams(-2, -2));
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    for (RadioButton other : radios) other.setChecked(other == r);
                    pr.edit().putInt("theme", index).apply();
                    reload();
                }
            });
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }
}
