package com.paam.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Pengaturan bergaya aplikasi AI: PAAM Mengambang, izin, suara, dan akun AI. */
public class SettingsActivity extends Activity {

    private LinearLayout isi;
    private TextView subAkses, subMik, subKey;
    private Voice voice;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        voice = new Voice(this);

        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable latar = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF170B13, 0xFF090B12, 0xFF101827});
        akar.setBackground(latar);

        LinearLayout atas = new LinearLayout(this);
        atas.setOrientation(LinearLayout.HORIZONTAL);
        atas.setGravity(Gravity.CENTER_VERTICAL);
        atas.setPadding(dp(8), dp(10), dp(16), dp(10));
        TextView kembali = UI.tv(this, "\u2190", 26, Color.WHITE);
        kembali.setPadding(dp(14), dp(4), dp(14), dp(4));
        kembali.setOnClickListener(v -> finish());
        atas.addView(kembali);
        TextView judul = UI.tv(this, "Pengaturan", 20, Color.WHITE);
        judul.setTypeface(Typeface.DEFAULT_BOLD);
        atas.addView(judul);
        akar.addView(atas);

        ScrollView gulung = new ScrollView(this);
        isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setPadding(dp(16), 0, dp(16), dp(32));
        gulung.addView(isi);
        akar.addView(gulung, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(akar);

        // ===== PAAM MENGAMBANG =====
        bagian("PAAM MENGAMBANG");
        Switch swBalon = new Switch(this);
        swBalon.setChecked(Pref.bubble(this));
        swBalon.setOnCheckedChangeListener((b, nyala) -> {
            Pref.sp(this).edit().putBoolean(Pref.BUBBLE, nyala).apply();
            if (nyala && !Pref.aksesAktif(this)) {
                Toast.makeText(this, "Nyalakan izin aksesibilitas PAAM dulu, tuan.", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });
        baris("PAAM Mengambang", "Balon pembantu muncul di atas semua aplikasi. Ketuk untuk memberi perintah.",
                swBalon, null);

        subAkses = baris("Izin aksesibilitas", "", chevron(),
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        baris("Tombolnya abu-abu?",
                "Android membatasi aplikasi di luar Play Store. Buka Info Aplikasi PAAM, ketuk titik tiga di pojok kanan atas, lalu pilih \"Izinkan pengaturan terbatas\".",
                chevron(), v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));

        // ===== SUARA =====
        bagian("SUARA");
        Switch swSuara = new Switch(this);
        swSuara.setChecked(Pref.suara(this));
        swSuara.setOnCheckedChangeListener((b, nyala) ->
                Pref.sp(this).edit().putBoolean(Pref.SUARA, nyala).apply());
        baris("Bacakan jawaban", "PAAM membacakan setiap jawaban dengan suara. Di mode suara, selalu dibacakan.",
                swSuara, null);
        subMik = baris("Izin mikrofon", "", chevron(), v -> {
            if (!Voice.izinMik(this)) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 9);
            } else {
                Toast.makeText(this, "Izin mikrofon sudah aktif, tuan.", Toast.LENGTH_SHORT).show();
            }
        });
        baris("Tes suara", "Dengarkan suara PAAM", chevron(),
                v -> voice.bicara("Halo tuan, suara saya sudah siap. Apa perintah Anda?", null));

        // ===== AKUN AI =====
        bagian("AKUN AI");
        subKey = baris("API key Gemini", "", new TextView(this), null);
        final EditText kotakKey = new EditText(this);
        kotakKey.setHint(Pref.adaKeyBawaan()
                ? "Kosongkan untuk memakai key otomatis"
                : "Tempel API key Gemini di sini");
        kotakKey.setHintTextColor(0xFF777777);
        kotakKey.setTextColor(Color.WHITE);
        kotakKey.setTextSize(14);
        kotakKey.setSingleLine(true);
        kotakKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        kotakKey.setPadding(dp(14), dp(12), dp(14), dp(12));
        kotakKey.setBackground(UI.bulat(this, 0xCC202633, 0x66FFFFFF, 16));
        kotakKey.setText(Pref.keySendiri(this));
        LinearLayout.LayoutParams lpKey = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpKey.topMargin = dp(8);
        isi.addView(kotakKey, lpKey);

        TextView simpan = UI.tv(this, "Simpan key", 15, Color.WHITE);
        simpan.setTypeface(Typeface.DEFAULT_BOLD);
        simpan.setGravity(Gravity.CENTER);
        simpan.setPadding(dp(16), dp(12), dp(16), dp(12));
        simpan.setBackground(UI.bulat(this, UI.MERAH, 0xFF7A0A0A, 12));
        simpan.setOnClickListener(v -> {
            Pref.sp(this).edit().putString(Pref.KEY, kotakKey.getText().toString().trim()).apply();
            Toast.makeText(this, "Key tersimpan, tuan.", Toast.LENGTH_SHORT).show();
            perbaruiKey();
        });
        LinearLayout.LayoutParams lpSimpan = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpSimpan.topMargin = dp(10);
        isi.addView(simpan, lpSimpan);

        // ===== DATA =====
        bagian("DATA");
        baris("Hapus riwayat obrolan", "Menghapus semua percakapan di aplikasi ini", chevron(), v -> {
            Brain.get(this).kosongkan();
            Toast.makeText(this, "Riwayat dihapus, tuan.", Toast.LENGTH_SHORT).show();
        });

        TextView catatan = UI.tv(this,
                "Perintah layar yang bisa diucapkan: buka <aplikasi>, kembali, beranda, aplikasi terbaru, notifikasi, "
                        + "screenshot, gulir bawah/atas, ketuk <tulisan>, dan baca layar.\n\n"
                        + "Perintah \"baca layar\" mengirim teks yang tampil di layar ke Google Gemini agar bisa dijawab, "
                        + "dan hanya dijalankan saat tuan memintanya. Kolom kata sandi dilewati.",
                12, 0xFF777777);
        catatan.setPadding(0, dp(24), 0, 0);
        isi.addView(catatan);
    }

    @Override
    protected void onResume() {
        super.onResume();
        subAkses.setText(Pref.aksesAktif(this)
                ? "Aktif. PAAM bisa mengakses layar dan tampil di atas aplikasi."
                : "Belum aktif. Ketuk, pilih PAAM, lalu nyalakan.");
        subMik.setText(Voice.izinMik(this) ? "Aktif" : "Belum aktif. Ketuk untuk mengizinkan.");
        perbaruiKey();
    }

    private void perbaruiKey() {
        if (!Pref.keySendiri(this).isEmpty()) {
            subKey.setText("Memakai key yang tuan simpan sendiri.");
        } else if (Pref.adaKeyBawaan()) {
            subKey.setText("Terpasang otomatis. Tidak perlu diisi.");
        } else {
            subKey.setText("Belum ada. Tempel key di kolom bawah lalu simpan.");
        }
    }

    @Override
    protected void onDestroy() {
        voice.tutup();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        super.onRequestPermissionsResult(kode, izin, hasil);
        if (kode == 9) {
            subMik.setText(hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED
                    ? "Aktif" : "Belum aktif. Ketuk untuk mengizinkan.");
        }
    }

    // ---------- pembantu ----------
    private int dp(int v) {
        return UI.dp(this, v);
    }

    private void bagian(String nama) {
        TextView t = UI.tv(this, nama, 12, 0xFFFF6A6A);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(24), 0, dp(4));
        isi.addView(t);
    }

    private View chevron() {
        return UI.tv(this, "\u203A", 24, 0xFF888888);
    }

    /** Satu baris pengaturan. Mengembalikan teks keterangannya supaya bisa diperbarui. */
    private TextView baris(String judul, String ket, View kanan, View.OnClickListener aksi) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        b.setBackground(UI.bulat(this, 0x66252C3A, 0x22FFFFFF, 16));

        LinearLayout kiri = new LinearLayout(this);
        kiri.setOrientation(LinearLayout.VERTICAL);
        TextView j = UI.tv(this, judul, 16, Color.WHITE);
        kiri.addView(j);
        TextView k = UI.tv(this, ket, 13, 0xFF8C8C8C);
        k.setPadding(0, dp(2), 0, 0);
        kiri.addView(k);
        b.addView(kiri, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lpKanan = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpKanan.leftMargin = dp(12);
        b.addView(kanan, lpKanan);

        if (aksi != null) b.setOnClickListener(aksi);
        isi.addView(b);
        return k;
    }
}
