package com.paam.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Mode suara layar penuh: PAAM mendengar, menjawab dengan suara, lalu mendengar lagi. */
public class VoiceActivity extends Activity {

    private Brain brain;
    private Voice voice;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private View lingkaran;
    private TextView status, transkrip, balasan;
    private boolean aktif = false;
    private int gagalBeruntun = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        brain = Brain.get(this);
        voice = new Voice(this);

        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        akar.setBackgroundColor(Color.BLACK);
        akar.setGravity(Gravity.CENTER_HORIZONTAL);
        akar.setPadding(dp(24), dp(20), dp(24), dp(24));

        TextView tutup = UI.tv(this, "\u2715  Selesai", 15, Color.WHITE);
        tutup.setPadding(dp(8), dp(8), dp(8), dp(8));
        tutup.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams lpTutup = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTutup.gravity = Gravity.START;
        akar.addView(tutup, lpTutup);

        TextView judul = UI.tv(this, "PAAM", 28, UI.MERAH_TERANG);
        judul.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams lpJudul = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpJudul.topMargin = dp(16);
        akar.addView(judul, lpJudul);

        lingkaran = new View(this);
        lingkaran.setBackground(UI.lingkaran(this, UI.MERAH));
        lingkaran.setOnClickListener(v -> ketukLingkaran());
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(dp(150), dp(150));
        lpL.topMargin = dp(48);
        lpL.bottomMargin = dp(32);
        akar.addView(lingkaran, lpL);

        status = UI.tv(this, "Ketuk lingkaran untuk bicara", 18, Color.WHITE);
        status.setGravity(Gravity.CENTER);
        akar.addView(status);

        transkrip = UI.tv(this, "", 15, 0xFFFF8A8A);
        transkrip.setGravity(Gravity.CENTER);
        transkrip.setPadding(0, dp(16), 0, 0);
        akar.addView(transkrip);

        ScrollView gulung = new ScrollView(this);
        balasan = UI.tv(this, "", 16, 0xFFE8E8E8);
        balasan.setGravity(Gravity.CENTER_HORIZONTAL);
        balasan.setPadding(0, dp(16), 0, 0);
        gulung.addView(balasan);
        akar.addView(gulung, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(akar);
    }

    @Override
    protected void onStart() {
        super.onStart();
        mulai();
    }

    @Override
    protected void onStop() {
        aktif = false;
        ui.removeCallbacksAndMessages(null);
        voice.batal();
        voice.diam();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        voice.tutup();
        super.onDestroy();
    }

    private int dp(int v) {
        return UI.dp(this, v);
    }

    private void ketukLingkaran() {
        if (aktif) {
            aktif = false;
            ui.removeCallbacksAndMessages(null);
            voice.batal();
            voice.diam();
            aturStatus("Ketuk lingkaran untuk bicara");
            lingkaran.setScaleX(1f);
            lingkaran.setScaleY(1f);
        } else {
            mulai();
        }
    }

    private void mulai() {
        if (!Voice.izinMik(this)) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 8);
            return;
        }
        aktif = true;
        gagalBeruntun = 0;
        dengar();
    }

    private void aturStatus(String s) {
        status.setText(s);
    }

    private void dengar() {
        if (!aktif) return;
        aturStatus("Mendengarkan...");
        voice.dengar(new Voice.Dengar() {
            @Override
            public void sebagian(String teks) {
                transkrip.setText(teks);
            }

            @Override
            public void akhir(String teks) {
                lingkaran.setScaleX(1f);
                lingkaran.setScaleY(1f);
                if (teks.isEmpty()) {
                    ulangi();
                    return;
                }
                gagalBeruntun = 0;
                kirim(teks);
            }

            @Override
            public void galat(int kode) {
                lingkaran.setScaleX(1f);
                lingkaran.setScaleY(1f);
                if (!aktif) return;
                if (kode == SpeechRecognizer.ERROR_NO_MATCH || kode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    ulangi();
                } else if (kode == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    voice.batal();
                    ui.postDelayed(VoiceActivity.this::dengar, 800);
                } else {
                    aktif = false;
                    aturStatus(Voice.pesanGalat(kode));
                }
            }

            @Override
            public void level(float rms) {
                float skala = 1f + Math.max(0f, rms) / 22f;
                lingkaran.setScaleX(skala);
                lingkaran.setScaleY(skala);
            }
        });
    }

    private void ulangi() {
        gagalBeruntun++;
        if (gagalBeruntun >= 3) {
            aktif = false;
            aturStatus("Tidak ada suara terdengar. Ketuk lingkaran untuk bicara lagi.");
            return;
        }
        ui.postDelayed(this::dengar, 400);
    }

    private void kirim(String teks) {
        aturStatus("Berpikir...");
        transkrip.setText("\u276F " + teks);
        balasan.setText("");
        brain.handle(teks, j -> {
            balasan.setText(j);
            if (!aktif) return;
            aturStatus("Berbicara...");
            voice.bicara(j, () -> {
                if (aktif) dengar();
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int kode, String[] izin, int[] hasil) {
        super.onRequestPermissionsResult(kode, izin, hasil);
        if (kode == 8) {
            if (hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED) mulai();
            else aturStatus("Izin mikrofon diperlukan, tuan.");
        }
    }
}
