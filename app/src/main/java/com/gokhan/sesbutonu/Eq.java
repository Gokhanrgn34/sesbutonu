package com.gokhan.sesbutonu;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;

/** Tüm sese uygulanan ekolayzır (ses oturumu 0). Her cihaz desteklemeyebilir. */
final class Eq {
    static final String[] PRESETS = {"Düz", "Bas", "Tiz", "Vokal", "Rock", "Pop"};

    private Equalizer eq;
    private BassBoost bass;

    /** Efektleri kurar; cihaz izin vermiyorsa false döner. */
    boolean open(Context c) {
        if (eq == null) {
            try {
                eq = new Equalizer(1000, 0);
            } catch (Throwable e) {
                return false;
            }
            try {
                bass = new BassBoost(1000, 0);
            } catch (Throwable e) {
                bass = null;
            }
        }
        apply(c);
        return true;
    }

    void apply(Context c) {
        if (eq == null) return;
        SharedPreferences pr = Prefs.get(c);
        boolean on = pr.getBoolean("eqOn", false);
        try {
            for (short b = 0; b < bands(); b++) eq.setBandLevel(b, (short) level(c, b));
            eq.setEnabled(on);
            if (bass != null) {
                int strength = pr.getInt("bass", 0);
                bass.setStrength((short) strength);
                bass.setEnabled(on && strength > 0);
            }
        } catch (RuntimeException e) {
            release();
        }
    }

    boolean hasBass() {
        return bass != null;
    }

    int bands() {
        return eq == null ? 0 : eq.getNumberOfBands();
    }

    int min() {
        return eq.getBandLevelRange()[0];
    }

    int max() {
        return eq.getBandLevelRange()[1];
    }

    /** Bandın merkez frekansı (Hz). */
    int hz(int band) {
        return eq.getCenterFreq((short) band) / 1000;
    }

    int level(Context c, int band) {
        return Math.max(min(), Math.min(max(), Prefs.get(c).getInt("eqBand" + band, 0)));
    }

    void preset(Context c, int p) {
        SharedPreferences.Editor e = Prefs.get(c).edit();
        for (int b = 0; b < bands(); b++) {
            int f = hz(b);
            boolean low = f < 250, high = f > 3000;
            int db;
            switch (p) {
                case 1: db = low ? 7 : f < 600 ? 3 : 0; break;
                case 2: db = high ? 6 : f > 1500 ? 3 : 0; break;
                case 3: db = low ? -2 : high ? 0 : 5; break;
                case 4: db = low ? 5 : high ? 4 : -1; break;
                case 5: db = low ? -1 : high ? -1 : 4; break;
                default: db = 0;
            }
            e.putInt("eqBand" + b, db * 100);
        }
        e.apply();
        apply(c);
    }

    void release() {
        if (eq != null) eq.release();
        if (bass != null) bass.release();
        eq = null;
        bass = null;
    }
}
