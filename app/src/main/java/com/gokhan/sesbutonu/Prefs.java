package com.gokhan.sesbutonu;

import android.content.Context;
import android.content.SharedPreferences;

/** Ayarlar ve renk efektleri. */
final class Prefs {
    static final String[] THEME_NAMES = {"Beyaz", "Pembe", "Sarı", "Gün batımı", "Mor", "Buz", "Neon", "Gökkuşağı"};
    static final int[][] THEMES = {
            {0xFFE9D8F0, 0xFFE9D8F0},
            {0xFFF46BF0, 0xFFD94BE0},
            {0xFFF6F03A, 0xFF9BE03A},
            {0xFFFFC14D, 0xFFFF8FC8},
            {0xFF8E6CFF, 0xFFC79BFF},
            {0xFFBDF6EE, 0xFFF3EAFF},
            {0xFFB6FF1F, 0xFFFF5CF0},
            {0xFFFF5F6D, 0xFFFFD84D, 0xFF5CE68A, 0xFF4DB8FF, 0xFFC56BFF},
    };

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("ayarlar", Context.MODE_PRIVATE);
    }

    static int[] colors(Context c) {
        int i = get(c).getInt("theme", 0);
        return THEMES[i >= 0 && i < THEMES.length ? i : 0];
    }
}
