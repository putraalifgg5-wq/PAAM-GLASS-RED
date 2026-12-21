package com.paam.jarvis;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.List;

/**
 * Layanan aksesibilitas PAAM. Tugasnya:
 * 1) menampilkan balon mengambang + panel perintah di atas aplikasi lain (tanpa izin overlay terpisah),
 * 2) melakukan aksi layar (kembali, beranda, gulir, ketuk, dll) dan membaca isi layar atas perintah tuan.
 */
public class PaamAccessibilityService extends AccessibilityService {

    static PaamAccessibilityService instance;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private Brain brain;
    private Voice voice;

    private TextView balon, catatan, statusBerpikir, mik;
    private LinearLayout panel;
    private ScrollView gulung;
    private EditText kotakInput;
    private WindowManager.LayoutParams lpBalon, lpPanel;
    private boolean balonTerpasang = false, panelTampil = false;

    private int awalX, awalY;
    private float sentuhX, sentuhY;
    private boolean bergeser;

    private final SharedPreferences.OnSharedPreferenceChangeListener pantau = (sp, kunci) -> {
        if (Pref.BUBBLE.equals(kunci)) ui.post(this::terapkanBalon);
    };

    // ================= SIKLUS HIDUP =================

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        brain = Brain.get(this);
        voice = new Voice(this);
        buatPanel();
        buatBalon();
        tambah("PAAM", UI.MERAH_TERANG, "hallo tuan apa perintah mu");
        Pref.sp(this).registerOnSharedPreferenceChangeListener(pantau);
        terapkanBalon();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        bersihkan();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        bersihkan();
        super.onDestroy();
    }

    private void bersihkan() {
        instance = null;
        try {
            Pref.sp(this).unregisterOnSharedPreferenceChangeListener(pantau);
            if (panelTampil && panel != null) wm.removeView(panel);
            if (balonTerpasang && balon != null) wm.removeView(balon);
        } catch (Exception ignored) {
        }
        panelTampil = false;
        balonTerpasang = false;
        if (voice != null) {
            voice.tutup();
            voice = null;
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    // ================= BALON & PANEL =================

    private int dp(int v) {
        return UI.dp(this, v);
    }

    private void terapkanBalon() {
        if (wm == null) return;
        if (Pref.bubble(this)) {
            if (!balonTerpasang) {
                wm.addView(balon, lpBalon);
                balonTerpasang = true;
            }
            balon.setVisibility(panelTampil ? View.GONE : View.VISIBLE);
        } else {
            tutupPanel();
            if (balonTerpasang) {
                wm.removeView(balon);
                balonTerpasang = false;
            }
        }
    }

    private void buatBalon() {
        balon = new TextView(this);
        balon.setText("P");
        balon.setTextColor(Color.WHITE);
        balon.setTextSize(24);
        balon.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        balon.setGravity(Gravity.CENTER);
        GradientDrawable g = UI.lingkaran(this, UI.MERAH);
        g.setStroke(dp(2), 0xFF7A0A0A);
        balon.setBackground(g);
        balon.setElevation(dp(6));

        lpBalon = new WindowManager.LayoutParams(dp(56), dp(56),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lpBalon.gravity = Gravity.TOP | Gravity.START;
        lpBalon.x = dp(12);
        lpBalon.y = dp(220);

        balon.setOnTouchListener((v, e) -> {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    awalX = lpBalon.x;
                    awalY = lpBalon.y;
                    sentuhX = e.getRawX();
                    sentuhY = e.getRawY();
                    bergeser = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - sentuhX;
                    float dy = e.getRawY() - sentuhY;
                    if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) bergeser = true;
                    if (bergeser) {
                        lpBalon.x = (int) (awalX + dx);
                        lpBalon.y = (int) (awalY + dy);
                        wm.updateViewLayout(balon, lpBalon);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!bergeser) bukaPanel();
                    return true;
                default:
                    return false;
            }
        });
    }

    private void buatPanel() {
        int lebar = getResources().getDisplayMetrics().widthPixels - dp(24);

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(12));
        GradientDrawable bg = UI.bulat(this, 0xF2080808, UI.MERAH, 18);
        bg.setStroke(dp(2), UI.MERAH);
        panel.setBackground(bg);

        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.CENTER_VERTICAL);
        TextView judul = UI.tv(this, "PAAM", 18, UI.MERAH_TERANG);
        judul.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        baris.addView(judul, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView tutup = UI.tv(this, "\u2715", 20, Color.WHITE);
        tutup.setPadding(dp(14), dp(4), dp(4), dp(4));
        tutup.setOnClickListener(v -> tutupPanel());
        baris.addView(tutup);
        panel.addView(baris);

        catatan = UI.tv(this, "", 14, 0xFFEAEAEA);
        catatan.setPadding(dp(4), dp(6), dp(4), dp(6));
        gulung = new ScrollView(this);
        gulung.addView(catatan);
        panel.addView(gulung, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220)));

        statusBerpikir = UI.tv(this, "PAAM sedang berpikir...", 12, 0xFF888888);
        statusBerpikir.setVisibility(View.GONE);
        panel.addView(statusBerpikir);

        LinearLayout masuk = new LinearLayout(this);
        masuk.setOrientation(LinearLayout.HORIZONTAL);
        masuk.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lpMasuk = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpMasuk.topMargin = dp(8);

        kotakInput = new EditText(this);
        kotakInput.setHint("Di sini masukan apa yang ingin di perintah");
        kotakInput.setHintTextColor(0xFF777777);
        kotakInput.setTextColor(Color.WHITE);
        kotakInput.setTextSize(14);
        kotakInput.setSingleLine(true);
        kotakInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        kotakInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        kotakInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        kotakInput.setBackground(UI.bulat(this, 0xFF1A1A1A, 0xFF3A3A3A, 12));
        kotakInput.setOnEditorActionListener((v, aksi, ev) -> {
            kirim(kotakInput.getText().toString(), false);
            return true;
        });
        masuk.addView(kotakInput, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        mik = UI.tv(this, "\uD83C\uDF99", 20, Color.WHITE);
        mik.setGravity(Gravity.CENTER);
        mik.setOnClickListener(v -> tombolMik());
        LinearLayout.LayoutParams lpMik = new LinearLayout.LayoutParams(dp(42), dp(42));
        lpMik.leftMargin = dp(6);
        masuk.addView(mik, lpMik);

        TextView kirim = UI.tv(this, "Kirim", 14, Color.WHITE);
        kirim.setTypeface(Typeface.DEFAULT_BOLD);
        kirim.setGravity(Gravity.CENTER);
        kirim.setPadding(dp(14), dp(10), dp(14), dp(10));
        kirim.setBackground(UI.bulat(this, UI.MERAH, 0xFF7A0A0A, 12));
        kirim.setOnClickListener(v -> kirim(kotakInput.getText().toString(), false));
        LinearLayout.LayoutParams lpKirim = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpKirim.leftMargin = dp(6);
        masuk.addView(kirim, lpKirim);
        panel.addView(masuk, lpMasuk);

        lpPanel = new WindowManager.LayoutParams(lebar, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lpPanel.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lpPanel.y = dp(48);
        lpPanel.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE;
    }

    private void bukaPanel() {
        if (panelTampil) return;
        wm.addView(panel, lpPanel);
        panelTampil = true;
        balon.setVisibility(View.GONE);
        kotakInput.requestFocus();
        ui.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && panelTampil) imm.showSoftInput(kotakInput, InputMethodManager.SHOW_IMPLICIT);
        }, 250);
    }

    private void tutupPanel() {
        if (!panelTampil) return;
        if (voice != null) {
            voice.batal();
            voice.diam();
        }
        mik.setBackground(null);
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(kotakInput.getWindowToken(), 0);
        wm.removeView(panel);
        panelTampil = false;
        if (balonTerpasang) balon.setVisibility(View.VISIBLE);
    }

    private void tambah(String awal, int warna, String isi) {
        SpannableString sp = new SpannableString(awal);
        sp.setSpan(new ForegroundColorSpan(warna), 0, awal.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        catatan.append(sp);
        catatan.append(" " + isi + "\n\n");
        gulung.post(() -> gulung.fullScroll(View.FOCUS_DOWN));
    }

    // ================= KIRIM & SUARA =================

    private void kirim(String teks, boolean denganSuara) {
        final String t = teks.trim();
        if (t.isEmpty()) return;
        kotakInput.setText("");
        tambah("\u276F", 0xFFFF6A6A, t);

        if (t.equalsIgnoreCase("/reset")) {
            brain.kosongkan();
            catatan.setText("");
            tambah("PAAM", UI.MERAH_TERANG, "Ingatan percakapan sudah dibersihkan, tuan.");
            return;
        }
        statusBerpikir.setVisibility(View.VISIBLE);
        final boolean bacakan = denganSuara || Pref.suara(this);
        brain.handle(t, j -> {
            statusBerpikir.setVisibility(View.GONE);
            tambah("PAAM", UI.MERAH_TERANG, j);
            if (bacakan && voice != null) voice.bicara(j, null);
        });
    }

    private void tombolMik() {
        if (voice == null) return;
        if (voice.mendengar) {
            voice.batal();
            mik.setBackground(null);
            return;
        }
        mik.setBackground(UI.lingkaran(this, UI.MERAH));
        voice.dengar(new Voice.Dengar() {
            @Override
            public void sebagian(String teks) {
                kotakInput.setText(teks);
                kotakInput.setSelection(teks.length());
            }

            @Override
            public void akhir(String teks) {
                mik.setBackground(null);
                if (!teks.isEmpty()) kirim(teks, true);
            }

            @Override
            public void galat(int kode) {
                mik.setBackground(null);
                tambah("PAAM", UI.MERAH_TERANG, Voice.pesanGalat(kode));
            }
        });
    }

    // ================= AKSI LAYAR (dipanggil Brain) =================

    /** Tutup panel dulu supaya aksi mengenai aplikasi di belakangnya, bukan panel PAAM sendiri. */
    void lakukan(Runnable r) {
        if (panelTampil) {
            tutupPanel();
            ui.postDelayed(r, 450);
        } else {
            r.run();
        }
    }

    void global(int id) {
        if (!performGlobalAction(id)) {
            Toast.makeText(this, "PAAM: aksi tidak berhasil dilakukan.", Toast.LENGTH_SHORT).show();
        }
    }

    private AccessibilityNodeInfo akarAplikasiLain() {
        try {
            List<AccessibilityWindowInfo> jendela = getWindows();
            for (AccessibilityWindowInfo w : jendela) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo r = w.getRoot();
                if (r == null) continue;
                CharSequence paket = r.getPackageName();
                if (paket != null && !getPackageName().contentEquals(paket)) return r;
            }
        } catch (Exception ignored) {
        }
        return getRootInActiveWindow();
    }

    void gulir(boolean maju) {
        AccessibilityNodeInfo akar = akarAplikasiLain();
        if (akar == null) {
            Toast.makeText(this, "PAAM: layar tidak terbaca.", Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayDeque<AccessibilityNodeInfo> antre = new ArrayDeque<>();
        antre.add(akar);
        while (!antre.isEmpty()) {
            AccessibilityNodeInfo n = antre.poll();
            if (n.isScrollable() && n.isVisibleToUser()) {
                if (n.performAction(maju ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                        : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
                    return;
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo anak = n.getChild(i);
                if (anak != null) antre.add(anak);
            }
        }
        Toast.makeText(this, "PAAM: tidak ada bagian yang bisa digulir.", Toast.LENGTH_SHORT).show();
    }

    void ketuk(String teks) {
        AccessibilityNodeInfo akar = akarAplikasiLain();
        if (akar != null) {
            List<AccessibilityNodeInfo> cocok = akar.findAccessibilityNodeInfosByText(teks);
            for (AccessibilityNodeInfo n : cocok) {
                AccessibilityNodeInfo x = n;
                while (x != null) {
                    if (x.isClickable() && x.isEnabled() && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return;
                    }
                    x = x.getParent();
                }
            }
        }
        Toast.makeText(this, "PAAM: tidak menemukan \"" + teks + "\" di layar.", Toast.LENGTH_SHORT).show();
    }

    /** Teks yang tampil di layar aplikasi lain (kolom kata sandi dilewati). */
    String bacaLayar() {
        AccessibilityNodeInfo akar = akarAplikasiLain();
        if (akar == null) return "";
        StringBuilder sb = new StringBuilder();
        kumpulkan(akar, sb, 0);
        String hasil = sb.toString().trim();
        return hasil.length() > 6000 ? hasil.substring(0, 6000) : hasil;
    }

    private void kumpulkan(AccessibilityNodeInfo n, StringBuilder sb, int kedalaman) {
        if (n == null || kedalaman > 40 || sb.length() > 6000) return;
        if (n.isVisibleToUser() && !n.isPassword()) {
            CharSequence t = n.getText();
            if (t == null || t.length() == 0) t = n.getContentDescription();
            if (t != null && t.length() > 0) sb.append(t).append('\n');
        }
        for (int i = 0; i < n.getChildCount(); i++) kumpulkan(n.getChild(i), sb, kedalaman + 1);
    }
}
