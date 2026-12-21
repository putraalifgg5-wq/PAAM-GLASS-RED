package com.paam.jarvis;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

final class Pref {
    static final String NAMA = "paam";
    static final String KEY = "gemini_key";
    static final String BUBBLE = "bubble_on";
    static final String SUARA = "jawab_suara";
    static final String RIWAYAT = "riwayat";

    private Pref() {
    }

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAMA, Context.MODE_PRIVATE);
    }

    static boolean bubble(Context c) {
        return sp(c).getBoolean(BUBBLE, true);
    }

    static boolean suara(Context c) {
        return sp(c).getBoolean(SUARA, false);
    }

    /** Key yang diketik sendiri di Pengaturan (kosong kalau belum). */
    static String keySendiri(Context c) {
        return sp(c).getString(KEY, "").trim();
    }

    /** Key yang dipasang otomatis saat APK dibangun. */
    static boolean adaKeyBawaan() {
        return !BuildConfig.GEMINI_KEY.trim().isEmpty();
    }

    /** Key yang dipakai: ketikan sendiri dulu, kalau kosong pakai key bawaan. */
    static String key(Context c) {
        String sendiri = keySendiri(c);
        return sendiri.isEmpty() ? BuildConfig.GEMINI_KEY.trim() : sendiri;
    }

    /** Apakah layanan aksesibilitas PAAM sudah dinyalakan di Pengaturan. */
    static boolean aksesAktif(Context c) {
        String daftar = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (daftar == null) return false;
        ComponentName cn = new ComponentName(c, PaamAccessibilityService.class);
        for (String s : daftar.split(":")) {
            if (s.equalsIgnoreCase(cn.flattenToString()) || s.equalsIgnoreCase(cn.flattenToShortString())) {
                return true;
            }
        }
        return false;
    }
}
