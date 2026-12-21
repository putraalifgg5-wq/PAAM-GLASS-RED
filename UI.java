package com.paam.jarvis;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

final class UI {
    static final int MERAH = 0xFFE01B1B;
    static final int MERAH_TERANG = 0xFFFF2A2A;
    static final int LATAR = 0xFF090B12;
    static final int KACA = 0xB8202532;
    static final int GARIS_KACA = 0x55FFFFFF;

    private UI() {
    }

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable bulat(Context c, int isi, int garis, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(isi);
        g.setCornerRadius(dp(c, radius));
        g.setStroke(dp(c, 1), garis);
        return g;
    }

    static GradientDrawable lingkaran(Context c, int isi) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(isi);
        return g;
    }

    static TextView tv(Context c, String isi, int sp, int warna) {
        TextView t = new TextView(c);
        t.setText(isi);
        t.setTextSize(sp);
        t.setTextColor(warna);
        return t;
    }
}
