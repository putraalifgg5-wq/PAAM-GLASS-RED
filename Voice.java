package com.paam.jarvis;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.Locale;

/** Pembungkus pengenal suara (mendengar) dan TextToSpeech (berbicara) berbahasa Indonesia. */
final class Voice {

    interface Dengar {
        void sebagian(String teks);

        void akhir(String teks);

        void galat(int kode);

        default void level(float rms) {
        }
    }

    private final Context ctx;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SpeechRecognizer sr;
    private TextToSpeech tts;
    private boolean ttsSiap = false;
    private String tundaTeks;
    private Runnable tundaSelesai;
    private Dengar aktif;
    boolean mendengar = false;

    Voice(Context c) {
        ctx = c.getApplicationContext();
        tts = new TextToSpeech(ctx, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(new Locale("id", "ID"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.getDefault());
                }
                tts.setSpeechRate(0.97f);
                ttsSiap = true;
                if (tundaTeks != null) {
                    String t = tundaTeks;
                    Runnable s = tundaSelesai;
                    tundaTeks = null;
                    tundaSelesai = null;
                    bicara(t, s);
                }
            } else if (tundaSelesai != null) {
                ui.post(tundaSelesai);
            }
        });
    }

    static boolean izinMik(Context c) {
        return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    static String pesanGalat(int kode) {
        switch (kode) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "Suara tidak terdengar, tuan. Coba lagi.";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "Pengenal suara butuh internet, tuan.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
            case -2:
                return "Izin mikrofon belum diberikan. Aktifkan di Pengaturan PAAM.";
            case -1:
                return "Pengenal suara tidak tersedia di HP ini. Pasang/aktifkan layanan suara Google.";
            default:
                return "Pengenal suara bermasalah (kode " + kode + ").";
        }
    }

    // ---------- mendengar ----------
    void dengar(Dengar d) {
        aktif = d;
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            d.galat(-1);
            return;
        }
        if (!izinMik(ctx)) {
            d.galat(-2);
            return;
        }
        diam();
        if (sr == null) {
            sr = SpeechRecognizer.createSpeechRecognizer(ctx);
            sr.setRecognitionListener(pendengar);
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
        mendengar = true;
        sr.startListening(i);
    }

    void batal() {
        mendengar = false;
        if (sr != null) sr.cancel();
    }

    private static String pertama(Bundle b) {
        ArrayList<String> r = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return (r != null && !r.isEmpty()) ? r.get(0) : "";
    }

    private final RecognitionListener pendengar = new RecognitionListener() {
        @Override
        public void onReadyForSpeech(Bundle params) {
        }

        @Override
        public void onBeginningOfSpeech() {
        }

        @Override
        public void onRmsChanged(float rmsdB) {
            if (aktif != null) aktif.level(rmsdB);
        }

        @Override
        public void onBufferReceived(byte[] buffer) {
        }

        @Override
        public void onEndOfSpeech() {
        }

        @Override
        public void onError(int error) {
            mendengar = false;
            if (aktif != null) aktif.galat(error);
        }

        @Override
        public void onResults(Bundle results) {
            mendengar = false;
            if (aktif != null) aktif.akhir(pertama(results));
        }

        @Override
        public void onPartialResults(Bundle partialResults) {
            String t = pertama(partialResults);
            if (aktif != null && !t.isEmpty()) aktif.sebagian(t);
        }

        @Override
        public void onEvent(int eventType, Bundle params) {
        }
    };

    // ---------- berbicara ----------
    void bicara(String teks, Runnable selesai) {
        String bersih = teks.replaceAll("[*#`_~]", "").replaceAll("https?://\\S+", "tautan").trim();
        if (bersih.length() > 3500) bersih = bersih.substring(0, 3500);
        if (bersih.isEmpty()) {
            if (selesai != null) ui.post(selesai);
            return;
        }
        if (!ttsSiap) {
            tundaTeks = bersih;
            tundaSelesai = selesai;
            return;
        }
        final Runnable akhir = selesai;
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
            }

            @Override
            public void onDone(String utteranceId) {
                if (akhir != null) ui.post(akhir);
            }

            @Override
            public void onError(String utteranceId) {
                if (akhir != null) ui.post(akhir);
            }
        });
        tts.speak(bersih, TextToSpeech.QUEUE_FLUSH, null, "paam-" + System.nanoTime());
    }

    void diam() {
        tundaTeks = null;
        tundaSelesai = null;
        if (ttsSiap) tts.stop();
    }

    void tutup() {
        batal();
        if (sr != null) {
            sr.destroy();
            sr = null;
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        ttsSiap = false;
    }
}
