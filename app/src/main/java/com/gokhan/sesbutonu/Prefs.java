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

    /** Arayüz teması: arka plan, kart ve vurgu rengi. */
    static final class Skin {
        final String name;
        final int bg, card, accent, fg, sub;
        final boolean light;

        Skin(String name, int bg, int card, int accent) {
            this.name = name;
            this.bg = bg;
            this.card = card;
            this.accent = accent;
            light = ((bg >> 16 & 255) * 299 + (bg >> 8 & 255) * 587 + (bg & 255) * 114) / 1000 > 140;
            fg = light ? 0xFF1B1C20 : 0xFFFFFFFF;
            sub = light ? 0xFF5E616B : 0xFFC4C6D0;
        }
    }

    static final Skin[] SKINS = {
            new Skin("Gece", 0xFF0F1115, 0xFF1C2029, 0xFF4A9BFF),
            new Skin("AMOLED Siyah", 0xFF000000, 0xFF141414, 0xFF00E5A0),
            new Skin("Bordo", 0xFF1C0818, 0xFF5A2845, 0xFF4A9BFF),
            new Skin("Okyanus", 0xFF061A2B, 0xFF0F3552, 0xFF29C5F6),
            new Skin("Orman", 0xFF0A1A10, 0xFF18382A, 0xFF4CD964),
            new Skin("Gün batımı", 0xFF24100C, 0xFF55251C, 0xFFFF8A3D),
            new Skin("Mor Rüya", 0xFF150B2E, 0xFF2F1D5C, 0xFFA77BFF),
            new Skin("Neon", 0xFF07070D, 0xFF15152A, 0xFFFF2BD6),
            new Skin("Matrix", 0xFF000A02, 0xFF062010, 0xFF39FF14),
            new Skin("Lav", 0xFF180404, 0xFF401010, 0xFFFF4438),
            new Skin("Altın", 0xFF12100A, 0xFF2B2517, 0xFFE8B923),
            new Skin("Buzul", 0xFF0B1D24, 0xFF1C3F4A, 0xFF7FE7E0),
            new Skin("Gül Kurusu", 0xFF2A161C, 0xFF55313D, 0xFFFF7FA5),
            new Skin("Kahve", 0xFF1B120D, 0xFF3A2A20, 0xFFD39B6A),
            new Skin("Grafit", 0xFF1E1F22, 0xFF33353A, 0xFFC9CDD4),
            new Skin("Kırmızı Yarış", 0xFF0D0D0F, 0xFF222226, 0xFFFF1F3D),
            new Skin("Açık", 0xFFF2F3F7, 0xFFFFFFFF, 0xFF1A73E8),
            new Skin("Pembe Açık", 0xFFFDF0F5, 0xFFFFFFFF, 0xFFE0408A),
            new Skin("Nane", 0xFFEAF7F1, 0xFFFFFFFF, 0xFF0E9F6E),
            new Skin("Krem", 0xFFF7F1E3, 0xFFFFFCF4, 0xFFB8690F)
    };

    static Skin skin(Context c) {
        int i = get(c).getInt("skin", 0);
        return SKINS[i >= 0 && i < SKINS.length ? i : 0];
    }

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("ayarlar", Context.MODE_PRIVATE);
    }

    static int[] colors(Context c) {
        int i = get(c).getInt("theme", 0);
        return THEMES[i >= 0 && i < THEMES.length ? i : 0];
    }
}
