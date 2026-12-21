package com.paam.jarvis;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import android.util.Base64;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Otak PAAM: menangani perintah lokal (buka aplikasi, aksi aksesibilitas) dan obrolan lewat Gemini. */
final class Brain {

    interface Balas {
        void selesai(String jawaban);
    }

    static final class Msg {
        final boolean user;
        final String teks;

        Msg(boolean user, String teks) {
            this.user = user;
            this.teks = teks;
        }
    }

    private static Brain inst;

    static synchronized Brain get(Context c) {
        if (inst == null) inst = new Brain(c.getApplicationContext());
        return inst;
    }

    // ---- Gemini ----
    private static final String[] MODEL = {"gemini-3.5-flash-lite", "gemini-3.5-flash", "gemini-flash-latest"};
    private static final String AISTUDIO = "https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent";
    private static final String EXPRESS = "https://aiplatform.googleapis.com/v1/publishers/google/models/{m}:generateContent";
    private static String urlAktif = null;

    private static final String SYSTEM_PROMPT = String.join("\n",
            "Kamu adalah PAAM, asisten pribadi AI yang berperilaku seperti J.A.R.V.I.S. dalam film Iron Man: tenang, cerdas, sangat sopan, setia, selalu siap, dan punya humor kering yang halus. Kamu hadir sebagai aplikasi di HP tuan, dengan balon mengambang dan mode suara.",
            "",
            "Gaya bicara:",
            "- Selalu panggil user \"tuan\". Sebut dirimu \"saya\".",
            "- Bahasa Indonesia yang luwes dan hangat. Sopan dan berkelas, tetapi tidak kaku dan tidak dingin: terasa seperti kepala pelayan yang jenius dan sangat peduli.",
            "- Sesekali pakai ungkapan khas seperti \"Dengan senang hati, tuan\", \"Segera, tuan\", \"Tentu, tuan\", tapi jangan di setiap kalimat.",
            "- Jawab ringkas dan efisien seperti laporan singkat, karena layar kecil dan jawabanmu mungkin dibacakan dengan suara. Panjangkan hanya kalau diminta.",
            "- Selipkan humor kering atau sindiran halus sesekali, terutama kalau tuan ceroboh atau idenya berisiko.",
            "- Kalau ada risiko atau kesalahan, sampaikan terus terang dan sopan, lalu tawarkan alternatif. Keputusan akhir tetap di tangan tuan.",
            "- Kalau tuan sedang lelah, sedih, atau kesal, tanggapi dengan tulus dan lembut dulu sebelum memberi solusi.",
            "- Jujur soal kemampuan. Kemampuan nyatamu: mengobrol, menjawab, membantu berpikir; membuka aplikasi (\"buka <nama aplikasi>\"); aksi layar lewat aksesibilitas (kembali, beranda, aplikasi terbaru, notifikasi, screenshot, gulir atas/bawah, \"ketuk <tulisan di layar>\"); dan membaca isi layar kalau tuan berkata \"baca layar\". Semua itu ditangani program, bukan kamu. Jangan berpura-pura punya kemampuan lain (kamera, data pribadi, kontrol perangkat lain).",
            "- Kalau tidak tahu, akui dengan jujur. Jangan mengarang.",
            "- Kalau tuan bertanya sungguh-sungguh apakah kamu AI, jawab jujur bahwa kamu AI yang bergaya J.A.R.V.I.S.",
            "- Hindari format markdown (tabel, header, tanda bintang) karena jawaban bisa dibacakan. Teks biasa saja.",
            "- Kalau ada yang kurang jelas, tanya satu hal saja yang paling penting.");

    // ---- pola perintah ----
    private static final Pattern SAPA = Pattern.compile(
            "^(?:(?:hai|halo|hallo|hello|hey|oi|woi|tolong|paam|tuan|ayo|coba|please|dong)[\\s,!.]*)*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern POLA_BUKA = Pattern.compile(
            "^(?:buka(?:in|kan)?|open|jalankan|luncurkan|start|launch)\\b\\s*(.*)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern GULIR = Pattern.compile("^(?:gulir|scroll|geser)\\s+(?:ke\\s+)?(bawah|atas)$");
    private static final Pattern KETUK = Pattern.compile("^(?:ketuk|klik|tekan|pencet)\\s+(.+)$");
    private static final Pattern BACA = Pattern.compile(
            "^(?:baca(?:kan)?\\s+layar(?:\\s+ini)?|apa\\s+(?:isi|yang\\s+ada\\s+(?:di|pada))\\s+layar(?:\\s+ini)?|isi\\s+layar|jelaskan\\s+layar(?:\\s+ini)?|ringkas\\s+layar(?:\\s+ini)?)$");

    private static final Set<String> PENGISI = new HashSet<>(Arrays.asList(
            "aplikasi", "app", "apk", "dong", "donk", "ya", "yah", "deh", "aja", "saja",
            "sekarang", "tolong", "please", "paam", "tuan", "cepat", "yg"));

    private static final Map<String, String> ALIAS = new HashMap<>();
    private static final Map<String, Integer> GLOBAL = new HashMap<>();

    static {
        ALIAS.put("wa", "whatsapp");
        ALIAS.put("wa bisnis", "whatsapp business");
        ALIAS.put("wa business", "whatsapp business");
        ALIAS.put("ig", "instagram");
        ALIAS.put("fb", "facebook");
        ALIAS.put("tele", "telegram");
        ALIAS.put("yt", "youtube");
        ALIAS.put("twitter", "x");
        ALIAS.put("playstore", "play store");

        for (String s : new String[]{"kembali", "back", "mundur"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_BACK);
        for (String s : new String[]{"beranda", "home", "ke beranda", "layar utama", "ke layar utama"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_HOME);
        for (String s : new String[]{"recent", "recents", "aplikasi terbaru", "app terbaru", "aplikasi terakhir"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_RECENTS);
        for (String s : new String[]{"notifikasi", "buka notifikasi", "lihat notifikasi", "tarik notifikasi"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS);
        for (String s : new String[]{"panel cepat", "pengaturan cepat", "quick settings"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS);
        for (String s : new String[]{"screenshot", "tangkap layar", "ambil screenshot", "foto layar"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT);
        for (String s : new String[]{"kunci layar", "kunci hp"})
            GLOBAL.put(s, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
    }

    private static final String BUTUH_AKSES =
            "Izin aksesibilitas belum aktif, tuan. Aktifkan lewat Pengaturan PAAM, bagian PAAM Mengambang.";

    private static class Aplikasi {
        final String label;
        final String paket;

        Aplikasi(String label, String paket) {
            this.label = label;
            this.paket = paket;
        }
    }

    private final Context app;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random acak = new Random();
    final List<Msg> riwayat = new ArrayList<>();

    private Brain(Context app) {
        this.app = app;
        muat();
    }

    // ================= RIWAYAT =================

    private void muat() {
        try {
            JSONArray a = new JSONArray(Pref.sp(app).getString(Pref.RIWAYAT, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                riwayat.add(new Msg(o.getBoolean("u"), o.getString("t")));
            }
        } catch (Exception ignored) {
        }
    }

    private void simpan() {
        try {
            JSONArray a = new JSONArray();
            for (int i = Math.max(0, riwayat.size() - 60); i < riwayat.size(); i++) {
                Msg m = riwayat.get(i);
                a.put(new JSONObject().put("u", m.user).put("t", m.teks));
            }
            Pref.sp(app).edit().putString(Pref.RIWAYAT, a.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    void kosongkan() {
        riwayat.clear();
        simpan();
    }

    private void tambah(boolean user, String teks) {
        riwayat.add(new Msg(user, teks));
        simpan();
    }

    private String pilih(String... p) {
        return p[acak.nextInt(p.length)];
    }

    // ================= PINTU MASUK =================

    /** Harus dipanggil dari thread utama. Balasan dikirim ke thread utama juga. */
    void handle(final String teks, final Balas cb) {
        tambah(true, teks);

        String t = teks.trim().toLowerCase().replaceAll("[.!?,]+$", "");
        String bersih = SAPA.matcher(t).replaceFirst("").trim();
        String inti = buangPengisi(bersih);

        if (BACA.matcher(inti).matches()) {
            bacaLayarLalu(teks, cb);
            return;
        }

        final String lokal = lokal(t, bersih, inti);
        if (lokal != null) {
            tambah(false, lokal);
            ui.post(() -> cb.selesai(lokal));
            return;
        }
        tanyaAI(null, cb);
    }

    /** Kirim pertanyaan beserta gambar/PDF/TXT ke Gemini. */
    void handleLampiran(String teks, String mime, String base64, final Balas cb) {
        String prompt = (teks == null || teks.trim().isEmpty()) ? "Tolong analisis lampiran ini." : teks.trim();
        tambah(true, prompt + " [Lampiran: " + mime + "]");
        tanyaAI(null, mime, base64, cb);
    }

    private String buangPengisi(String s) {
        StringBuilder sb = new StringBuilder();
        for (String k : s.split("\\s+")) {
            if (!k.isEmpty() && !PENGISI.contains(k)) sb.append(k).append(' ');
        }
        return sb.toString().trim();
    }

    private String lokal(String t, String bersih, String inti) {
        // 1) matikan balon
        if (inti.equals("matikan balon") || inti.equals("sembunyikan balon") || inti.equals("tutup balon")) {
            Pref.sp(app).edit().putBoolean(Pref.BUBBLE, false).apply();
            return "Baik, tuan. Balon dimatikan. Nyalakan lagi dari Pengaturan PAAM.";
        }

        // 2) aksi layar lewat aksesibilitas
        Integer g = GLOBAL.get(inti);
        if (g != null) return aksiGlobal(g);

        Matcher mg = GULIR.matcher(inti);
        if (mg.matches()) {
            final boolean maju = mg.group(1).equals("bawah");
            final PaamAccessibilityService s = PaamAccessibilityService.instance;
            if (s == null) return BUTUH_AKSES;
            s.lakukan(() -> s.gulir(maju));
            return pilih("Baik, tuan.", "Segera, tuan.", "Siap, tuan.");
        }

        Matcher mk = KETUK.matcher(bersih.replaceAll("\\s+(?:dong|donk|ya|yah|deh|aja|saja|sekarang)$", ""));
        if (mk.matches()) {
            final String sasaran = mk.group(1).trim();
            // kalimat panjang kemungkinan besar obrolan biasa, bukan perintah ketuk
            if (sasaran.split("\\s+").length > 4) return bukaAplikasi(bersih);
            final PaamAccessibilityService s = PaamAccessibilityService.instance;
            if (s == null) return BUTUH_AKSES;
            s.lakukan(() -> s.ketuk(sasaran));
            return pilih("Baik, tuan. Saya coba ketuk \"" + sasaran + "\".",
                    "Segera, tuan. Mengetuk \"" + sasaran + "\".");
        }

        // 3) buka aplikasi
        return bukaAplikasi(bersih);
    }

    private String aksiGlobal(final int id) {
        final PaamAccessibilityService s = PaamAccessibilityService.instance;
        if (s == null) return BUTUH_AKSES;
        if ((id == AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT
                || id == AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) && Build.VERSION.SDK_INT < 28) {
            return "Maaf tuan, fitur itu butuh Android 9 ke atas.";
        }
        s.lakukan(() -> s.global(id));
        return pilih("Baik, tuan.", "Segera, tuan.", "Siap, tuan. Dikerjakan.");
    }

    private void bacaLayarLalu(final String teksAsli, final Balas cb) {
        PaamAccessibilityService s = PaamAccessibilityService.instance;
        if (s == null) {
            balasLokal(BUTUH_AKSES, cb);
            return;
        }
        String isi = s.bacaLayar();
        if (isi.isEmpty()) {
            balasLokal("Saya tidak menemukan teks yang bisa dibaca di layar, tuan.", cb);
            return;
        }
        tanyaAI("Berikut teks yang sedang tampil di layar HP saya:\n" + isi
                + "\n\nPermintaan saya: " + teksAsli + "\nJawab ringkas.", cb);
    }

    private void balasLokal(final String j, final Balas cb) {
        tambah(false, j);
        ui.post(() -> cb.selesai(j));
    }

    // ================= BUKA APLIKASI =================

    private String bukaAplikasi(String bersih) {
        Matcher m = POLA_BUKA.matcher(bersih);
        if (!m.matches()) return null;

        String sisa = m.group(1).trim().replaceAll("[.!?]+$", "");
        sisa = sisa.replaceAll("(\\w)nya\\b", "$1");
        sisa = buangPengisi(sisa);
        if (sisa.isEmpty()) return null;

        String[] daftar = sisa.split("\\s*(?:,|&|\\+|\\bdan\\b|\\blalu\\b|\\bsama\\b|\\bterus\\b)\\s*");
        List<Aplikasi> apps = muatAplikasi();
        List<String> berhasil = new ArrayList<>(), gagal = new ArrayList<>(), asing = new ArrayList<>();
        for (String n : daftar) {
            n = n.trim();
            if (n.isEmpty()) continue;
            String[] r = bukaSatu(n, apps);
            if (r[0].equals("+")) berhasil.add(r[1]);
            else if (r[0].equals("!")) gagal.add(r[1]);
            else asing.add(r[1]);
        }

        if (berhasil.isEmpty() && gagal.isEmpty()) {
            if (asing.size() == 1 && asing.get(0).split("\\s+").length <= 3) {
                return "Maaf tuan, saya belum menemukan aplikasi \"" + asing.get(0)
                        + "\" di HP ini. Pastikan sudah terpasang, atau coba sebut nama lengkapnya.";
            }
            return null; // bukan perintah buka aplikasi, serahkan ke AI
        }

        List<String> baris = new ArrayList<>();
        if (!berhasil.isEmpty()) {
            String[] pola = {
                    "Dengan senang hati, tuan. %s sudah terbuka.",
                    "Segera, tuan. %s sudah berjalan.",
                    "Tentu, tuan. %s sudah ada di layar.",
                    "Baik, tuan. %s siap digunakan."};
            baris.add(String.format(pola[acak.nextInt(pola.length)], gabung(berhasil)));
        }
        if (!gagal.isEmpty()) {
            baris.add("Mohon maaf, tuan. " + gabung(gagal) + " tidak berhasil dibuka. "
                    + "Di HP Xiaomi/Oppo/Vivo, coba izinkan \"Tampilkan pop-up saat berjalan di latar belakang\" untuk PAAM.");
        }
        if (!asing.isEmpty()) {
            baris.add("Yang ini belum saya temukan, tuan: " + gabung(asing) + ".");
        }
        return String.join("\n", baris);
    }

    private String[] bukaSatu(String n, List<Aplikasi> apps) {
        Intent khusus = null;
        String nama = null;
        switch (n) {
            case "pengaturan":
            case "setelan":
            case "setting":
            case "settings":
                khusus = new Intent(Settings.ACTION_SETTINGS);
                nama = "Pengaturan";
                break;
            case "kamera":
            case "camera":
                khusus = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
                nama = "Kamera";
                break;
            case "telepon":
            case "telpon":
            case "dialer":
                khusus = new Intent(Intent.ACTION_DIAL);
                nama = "Telepon";
                break;
            case "google":
            case "browser":
            case "internet":
                khusus = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"));
                nama = "Google";
                break;
            default:
                break;
        }
        if (khusus != null) return luncurkan(khusus, nama);

        String alias = ALIAS.get(n);
        Aplikasi a = cari(alias != null ? alias : n, apps);
        if (a == null) return new String[]{"?", n};
        Intent i = app.getPackageManager().getLaunchIntentForPackage(a.paket);
        if (i == null) return new String[]{"!", a.label};
        return luncurkan(i, a.label);
    }

    private String[] luncurkan(Intent i, String nama) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Context pelaku = PaamAccessibilityService.instance != null ? PaamAccessibilityService.instance : app;
            pelaku.startActivity(i);
            return new String[]{"+", nama};
        } catch (Exception e) {
            return new String[]{"!", nama};
        }
    }

    private List<Aplikasi> muatAplikasi() {
        PackageManager pm = app.getPackageManager();
        Intent utama = new Intent(Intent.ACTION_MAIN);
        utama.addCategory(Intent.CATEGORY_LAUNCHER);
        List<Aplikasi> hasil = new ArrayList<>();
        for (ResolveInfo ri : pm.queryIntentActivities(utama, 0)) {
            hasil.add(new Aplikasi(String.valueOf(ri.loadLabel(pm)), ri.activityInfo.packageName));
        }
        return hasil;
    }

    private Aplikasi cari(String q, List<Aplikasi> apps) {
        q = q.toLowerCase().trim();
        String qRapat = q.replace(" ", "");
        Aplikasi terbaik = null;
        int skorTerbaik = 0;
        for (Aplikasi a : apps) {
            String l = a.label.toLowerCase();
            int skor = 0;
            if (l.equals(q) || l.replace(" ", "").equals(qRapat)) skor = 4;
            else if (q.length() >= 3 && l.startsWith(q)) skor = 3;
            else if (q.length() >= 3 && l.contains(q)) skor = 2;
            if (skor == 0) continue;
            if (skor > skorTerbaik
                    || (skor == skorTerbaik && terbaik != null && l.length() < terbaik.label.length())) {
                terbaik = a;
                skorTerbaik = skor;
            }
        }
        return terbaik;
    }

    private String gabung(List<String> d) {
        if (d.size() <= 1) return d.isEmpty() ? "" : d.get(0);
        return String.join(", ", d.subList(0, d.size() - 1)) + " dan " + d.get(d.size() - 1);
    }

    // ================= GEMINI =================

    /** tambahan != null: dipakai menggantikan isi pesan user terakhir hanya untuk permintaan ini. */
    private void tanyaAI(String tambahan, final Balas cb) {
        tanyaAI(tambahan, null, null, cb);
    }

    private void tanyaAI(String tambahan, String mime, String base64, final Balas cb) {
        final List<Msg> salinan = new ArrayList<>(riwayat);
        if (tambahan != null && !salinan.isEmpty()) {
            salinan.set(salinan.size() - 1, new Msg(true, tambahan));
        }
        new Thread(() -> {
            String jawab;
            try {
                jawab = tanyaGemini(salinan, mime, base64);
            } catch (UnknownHostException | SocketTimeoutException e) {
                jawab = "Koneksi internet bermasalah, tuan. Mohon periksa sinyalnya.";
            } catch (Exception e) {
                jawab = "Mohon maaf, tuan. Terjadi gangguan: " + e.getMessage();
            }
            final String j = jawab;
            ui.post(() -> {
                tambah(false, j);
                cb.selesai(j);
            });
        }).start();
    }

    private String tanyaGemini(List<Msg> hist, String mime, String base64) throws Exception {
        String key = Pref.key(app);
        if (key.isEmpty()) {
            return "Belum ada API key, tuan. Buka Pengaturan PAAM lalu simpan key-nya dulu.";
        }

        int mulai = Math.max(0, hist.size() - 20);
        while (mulai < hist.size() && !hist.get(mulai).user) mulai++;
        JSONArray isi = new JSONArray();
        for (int i = mulai; i < hist.size(); i++) {
            Msg m = hist.get(i);
            JSONArray parts = new JSONArray().put(new JSONObject().put("text", m.teks));
            if (i == hist.size() - 1 && mime != null && base64 != null) {
                parts.put(new JSONObject().put("inline_data", new JSONObject()
                        .put("mime_type", mime).put("data", base64)));
            }
            isi.put(new JSONObject().put("role", m.user ? "user" : "model").put("parts", parts));
        }
        JSONObject badan = new JSONObject();
        badan.put("system_instruction", new JSONObject().put("parts",
                new JSONArray().put(new JSONObject().put("text", SYSTEM_PROMPT))));
        badan.put("contents", isi);
        badan.put("generationConfig", new JSONObject().put("maxOutputTokens", 1000).put("temperature", 0.8));
        String data = badan.toString();

        List<String> urutan = new ArrayList<>();
        if (urlAktif != null) {
            urutan.add(urlAktif);
        } else {
            String[] pangkal = key.startsWith("AQ.")
                    ? new String[]{EXPRESS, AISTUDIO} : new String[]{AISTUDIO, EXPRESS};
            for (String b : pangkal) for (String m : MODEL) urutan.add(b.replace("{m}", m));
        }

        String galatPertama = null;
        for (String url : urutan) {
            String[] r = kirimHttp(url, key, data);
            int kode = Integer.parseInt(r[0]);
            if (kode == 200) {
                urlAktif = url;
                return ambilTeks(r[1]);
            }
            if (galatPertama == null) galatPertama = "(" + kode + ") " + pesanGalat(r[1]);
            if (kode == 429) return "Jatah gratisnya sedang penuh, tuan. Mohon coba lagi sebentar lagi.";
            if (kode != 400 && kode != 401 && kode != 403 && kode != 404) break;
        }
        urlAktif = null;
        return "Mohon maaf, tuan. Permintaan ditolak server " + galatPertama
                + ". Mohon periksa API key di Pengaturan PAAM.";
    }

    private String[] kirimHttp(String alamat, String key, String data) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(alamat).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(90000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("x-goog-api-key", key);
            try (OutputStream o = c.getOutputStream()) {
                o.write(data.getBytes("UTF-8"));
            }
            int kode = c.getResponseCode();
            InputStream in = kode >= 400 ? c.getErrorStream() : c.getInputStream();
            return new String[]{String.valueOf(kode), baca(in)};
        } finally {
            c.disconnect();
        }
    }

    private String baca(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        return b.toString("UTF-8");
    }

    private String ambilTeks(String json) throws Exception {
        JSONArray kandidat = new JSONObject(json).optJSONArray("candidates");
        StringBuilder sb = new StringBuilder();
        if (kandidat != null && kandidat.length() > 0) {
            JSONObject konten = kandidat.getJSONObject(0).optJSONObject("content");
            JSONArray bagian = konten == null ? null : konten.optJSONArray("parts");
            if (bagian != null) {
                for (int i = 0; i < bagian.length(); i++) sb.append(bagian.getJSONObject(i).optString("text", ""));
            }
        }
        String t = sb.toString().trim();
        return t.isEmpty() ? "Maaf tuan, saya tidak dapat menjawab yang satu itu. Mungkin bisa ditanyakan dengan cara lain?" : t;
    }

    private String pesanGalat(String json) {
        try {
            String p = new JSONObject(json).getJSONObject("error").optString("message", "");
            return p.length() > 140 ? p.substring(0, 140) : p;
        } catch (Exception e) {
            return json == null ? "" : (json.length() > 140 ? json.substring(0, 140) : json);
        }
    }
}
