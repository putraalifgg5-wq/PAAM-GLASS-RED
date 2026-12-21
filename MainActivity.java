package com.paam.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import android.util.Base64;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Layar utama: obrolan seperti aplikasi AI, dengan tombol mikrofon, mode suara, dan pengaturan. */
public class MainActivity extends Activity {

    private Brain brain;
    private Voice voice;
    private LinearLayout daftar;
    private ScrollView gulung;
    private TextView berpikir, mik;
    private View sambutanView;
    private EditText input;
    private Uri lampiranUri;
    private String lampiranNama = "";
    private String lampiranMime = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        brain = Brain.get(this);
        voice = new Voice(this);

        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable latar = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF170B13, 0xFF090B12, 0xFF101827});
        akar.setBackground(latar);

        // ----- bilah atas -----
        LinearLayout atas = new LinearLayout(this);
        atas.setOrientation(LinearLayout.HORIZONTAL);
        atas.setGravity(Gravity.CENTER_VERTICAL);
        atas.setPadding(dp(16), dp(12), dp(8), dp(12));
        atas.setBackground(UI.bulat(this, 0x663A1822, 0x33FF5555, 22));
        TextView judul = UI.tv(this, "PAAM", 22, UI.MERAH_TERANG);
        judul.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        atas.addView(judul, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView suara = UI.tv(this, "Mode suara", 13, Color.WHITE);
        suara.setPadding(dp(14), dp(8), dp(14), dp(8));
        suara.setBackground(UI.bulat(this, 0x993A1724, 0x77FF5555, 18));
        suara.setOnClickListener(v -> startActivity(new Intent(this, VoiceActivity.class)));
        atas.addView(suara);

        TextView roda = UI.tv(this, "\u2699", 26, Color.WHITE);
        roda.setPadding(dp(14), dp(4), dp(10), dp(4));
        roda.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        atas.addView(roda);
        akar.addView(atas);

        // ----- daftar pesan -----
        FrameLayout tengah = new FrameLayout(this);
        daftar = new LinearLayout(this);
        daftar.setOrientation(LinearLayout.VERTICAL);
        daftar.setPadding(dp(16), dp(4), dp(16), dp(16));
        gulung = new ScrollView(this);
        gulung.addView(daftar);
        tengah.addView(gulung, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sambutan = new LinearLayout(this);
        sambutan.setOrientation(LinearLayout.VERTICAL);
        sambutan.setGravity(Gravity.CENTER);
        TextView besar = UI.tv(this, "PAAM", 54, 0xFFFF555F);
        besar.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        besar.setGravity(Gravity.CENTER);
        sambutan.addView(besar);
        TextView sapa = UI.tv(this, "Halo, tuan. Apa yang bisa saya bantu?", 15, 0xFFD6D9E2);
        sapa.setGravity(Gravity.CENTER);
        sambutan.addView(sapa);
        tengah.addView(sambutan, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        sambutanView = sambutan;
        akar.addView(tengah, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        berpikir = UI.tv(this, "PAAM sedang berpikir...", 12, 0xFF888888);
        berpikir.setPadding(dp(20), 0, dp(20), dp(4));
        berpikir.setVisibility(View.GONE);
        akar.addView(berpikir);

        // ----- kolom input -----
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), dp(4), dp(6), dp(4));
        bar.setBackground(UI.bulat(this, 0xCC202633, 0x66FFFFFF, 28));
        LinearLayout.LayoutParams lpBar = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBar.setMargins(dp(12), dp(6), dp(12), dp(12));

        input = new EditText(this);
        input.setHint("Di sini masukan apa yang ingin di perintah");
        input.setHintTextColor(0xFF777777);
        input.setTextColor(Color.WHITE);
        input.setTextSize(15);
        input.setBackground(null);
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        bar.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView lampir = UI.tv(this, "+", 26, UI.MERAH_TERANG);
        lampir.setGravity(Gravity.CENTER);
        lampir.setOnClickListener(v -> pilihLampiran());
        bar.addView(lampir, new LinearLayout.LayoutParams(dp(40), dp(44)));

        mik = UI.tv(this, "\uD83C\uDF99", 22, Color.WHITE);
        mik.setGravity(Gravity.CENTER);
        mik.setOnClickListener(v -> tombolMik());
        bar.addView(mik, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView kirim = UI.tv(this, "\u2191", 22, Color.WHITE);
        kirim.setTypeface(Typeface.DEFAULT_BOLD);
        kirim.setGravity(Gravity.CENTER);
        kirim.setBackground(UI.lingkaran(this, UI.MERAH));
        kirim.setOnClickListener(v -> kirim(input.getText().toString(), false));
        LinearLayout.LayoutParams lpKirim = new LinearLayout.LayoutParams(dp(44), dp(44));
        lpKirim.leftMargin = dp(4);
        bar.addView(kirim, lpKirim);

        akar.addView(bar, lpBar);
        setContentView(akar);
    }

    @Override
    protected void onResume() {
        super.onResume();
        gambarUlang();
    }

    @Override
    protected void onPause() {
        super.onPause();
        voice.batal();
        voice.diam();
        aturMik(false);
    }

    @Override
    protected void onDestroy() {
        voice.tutup();
        super.onDestroy();
    }

    private int dp(int v) {
        return UI.dp(this, v);
    }

    private void gambarUlang() {
        daftar.removeAllViews();
        for (Brain.Msg m : brain.riwayat) tampilPesan(m);
        aturSambutan();
        gulungKeBawah();
    }

    private void aturSambutan() {
        sambutanView.setVisibility(brain.riwayat.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void tampilPesan(Brain.Msg m) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        if (m.user) {
            TextView t = UI.tv(this, m.teks, 16, Color.WHITE);
            t.setTextIsSelectable(true);
            t.setPadding(dp(14), dp(10), dp(14), dp(10));
            t.setBackground(UI.bulat(this, 0xCC54202B, 0x66FF6670, 20));
            t.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.8));
            lp.gravity = Gravity.END;
            daftar.addView(t, lp);
        } else {
            LinearLayout kolom = new LinearLayout(this);
            kolom.setOrientation(LinearLayout.VERTICAL);
            kolom.setPadding(dp(14), dp(12), dp(14), dp(12));
            kolom.setBackground(UI.bulat(this, 0x77232B3A, 0x33FFFFFF, 18));
            TextView nama = UI.tv(this, "PAAM", 12, UI.MERAH_TERANG);
            nama.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            kolom.addView(nama);
            TextView t = UI.tv(this, m.teks, 16, 0xFFE8E8E8);
            t.setTextIsSelectable(true);
            t.setLineSpacing(0, 1.15f);
            kolom.addView(t);
            lp.gravity = Gravity.START;
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            daftar.addView(kolom, lp);
        }
    }

    private void gulungKeBawah() {
        gulung.post(() -> gulung.fullScroll(View.FOCUS_DOWN));
    }

    // ================= KIRIM =================

    private void kirim(String teks, boolean denganSuara) {
        final String t = teks.trim();
        if (t.isEmpty() && lampiranUri == null) return;
        input.setText("");

        if (t.equalsIgnoreCase("/reset")) {
            brain.kosongkan();
            gambarUlang();
            return;
        }
        final Uri fileTerpilih = lampiranUri;
        final String namaFile = lampiranNama;
        final String mimeFile = lampiranMime;
        lampiranUri = null; lampiranNama = ""; lampiranMime = "";
        final String teksKirim = t.isEmpty() ? "Tolong analisis lampiran ini." : t;
        tampilPesan(new Brain.Msg(true, teksKirim + (namaFile.isEmpty() ? "" : "\n📎 " + namaFile)));
        aturSambutan();
        gulungKeBawah();
        berpikir.setVisibility(View.VISIBLE);
        final boolean bacakan = denganSuara || Pref.suara(this);
        if (fileTerpilih != null) {
            berpikir.setText("PAAM sedang membaca lampiran...");
            new Thread(() -> {
                try {
                    byte[] bytes;
                    try (InputStream in = getContentResolver().openInputStream(fileTerpilih);
                         ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                        if (in == null) throw new Exception("File tidak dapat dibuka");
                        byte[] buf = new byte[8192]; int n; int total = 0;
                        while ((n = in.read(buf)) != -1) { total += n; if (total > 12 * 1024 * 1024) throw new Exception("Ukuran file maksimal 12 MB"); out.write(buf, 0, n); }
                        bytes = out.toByteArray();
                    }
                    String encoded = Base64.encodeToString(bytes, Base64.NO_WRAP);
                    brain.handleLampiran(teksKirim, mimeFile, encoded, j -> {
                        berpikir.setVisibility(View.GONE); tampilPesan(new Brain.Msg(false, j)); gulungKeBawah();
                        if (bacakan) voice.bicara(j, null);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> { berpikir.setVisibility(View.GONE); Toast.makeText(this, "Lampiran gagal dibaca: " + e.getMessage(), Toast.LENGTH_LONG).show(); });
                }
            }).start();
            return;
        }
        berpikir.setText("PAAM sedang berpikir...");
        brain.handle(t, j -> {
            berpikir.setVisibility(View.GONE);
            tampilPesan(new Brain.Msg(false, j));
            gulungKeBawah();
            if (bacakan) voice.bicara(j, null);
        });
    }

    private void pilihLampiran() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf", "text/plain"});
        startActivityForResult(i, 41);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 41 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String mime = getContentResolver().getType(uri);
            if (mime == null || !(mime.startsWith("image/") || mime.equals("application/pdf") || mime.equals("text/plain"))) {
                Toast.makeText(this, "Format didukung: gambar, PDF, dan TXT", Toast.LENGTH_LONG).show(); return;
            }
            String nama = "Lampiran";
            try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
                if (c != null && c.moveToFirst()) { int ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (ix >= 0) nama = c.getString(ix); }
            } catch (Exception ignored) {}
            lampiranUri = uri; lampiranNama = nama; lampiranMime = mime;
            input.setHint("Lampiran: " + nama + " — tulis pertanyaan...");
            Toast.makeText(this, "Lampiran dipilih: " + nama, Toast.LENGTH_SHORT).show();
        }
    }

    // ================= SUARA =================

    private void aturMik(boolean menyala) {
        mik.setBackground(menyala ? UI.lingkaran(this, UI.MERAH) : null);
    }

    private void tombolMik() {
        if (voice.mendengar) {
            voice.batal();
            aturMik(false);
            return;
        }
        if (!Voice.izinMik(this)) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
            return;
        }
        mulaiDengar();
    }

    private void mulaiDengar() {
        aturMik(true);
        voice.dengar(new Voice.Dengar() {
            @Override
            public void sebagian(String teks) {
                input.setText(teks);
                input.setSelection(teks.length());
            }

            @Override
            public void akhir(String teks) {
                aturMik(false);
                if (!teks.isEmpty()) kirim(teks, true);
            }

            @Override
            public void galat(int kode) {
                aturMik(false);
                Toast.makeText(MainActivity.this, Voice.pesanGalat(kode), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        super.onRequestPermissionsResult(kode, izin, hasil);
        if (kode == 7 && hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED) mulaiDengar();
    }
}
